package com.yang.code.schedule;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.entity.ArticleStat;
import com.yang.code.mapper.ArticleStatMapper;
import com.yang.code.service.ArticleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static com.yang.code.common.utils.RedisTypeUtils.toLong;

/**
 * 帖子统计数据定时同步任务
 * 将 Redis 中的高并发增量数据慢慢刷入 MySQL
 *
 * @author yang
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncPostStatTask {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ArticleStatMapper articleStatMapper;
    private final RedissonClient redissonClient;
    private final ArticleService articleService;

    /**
     * 每5分钟执行一次
     */
    @Scheduled(cron = "0 0/5 * * * ?")
    public void syncPostStats() {
        RLock lock = redissonClient.getLock(RedisKeyConstants.LOCK_SYNC_POST_STAT_TASK);
        boolean isLocked = false;
        try {
            isLocked = lock.tryLock(0, 10, TimeUnit.MINUTES);
            if (!isLocked) {
                log.info("[SyncPostStatTask] 未获取到分布式锁，当前节点跳过执行");
                return;
            }
            log.info("[SyncPostStatTask] 开始同步帖子增量统计数据...");

            // 每次拉取最多 200 个脏数据进行同步
            int batchSize = 200;
            for (int i = 0; i < 5; i++) { // 最多循环5次，防阻塞时间过长
                // 使用 SRANDMEMBER 随机拉取一批，不直接 SPOP（防止中途报错导致脏标记丢失）
                List<Object> dirtyPostIds = redisTemplate.opsForSet().randomMembers(RedisKeyConstants.POST_DIRTY_SET,
                        batchSize);

                if (CollectionUtils.isEmpty(dirtyPostIds)) {
                    log.info("[SyncPostStatTask] 脏数据桶为空，当前同步完成");
                    break;
                }

                for (Object rawPostId : dirtyPostIds) {
                    processOnePost(toLong(rawPostId));
                }
            }
            log.info("[SyncPostStatTask] 帖子统计数据同步任务阶段性结束");
        } catch (InterruptedException e) {
            log.error("[SyncPostStatTask] 获取锁被中断", e);
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("[SyncPostStatTask] 同步过程中发生系统异常", e);
        } finally {
            if (isLocked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void processOnePost(Long postId) {
        String deltaKey = RedisKeyConstants.postDelta(postId);

        // ===== 第一步：读取当前的增量数据 =====
        Map<Object, Object> deltaMap = redisTemplate.opsForHash().entries(deltaKey);
        if (CollectionUtils.isEmpty(deltaMap)) {
            // 没有增量数据了，可能是别人处理完了，直接把它从脏桶剔除
            redisTemplate.opsForSet().remove(RedisKeyConstants.POST_DIRTY_SET, String.valueOf(postId));
            return;
        }

        // 解析各个维度的增量
        long viewDelta = toLong(deltaMap.get("view_count"));
        long likeDelta = toLong(deltaMap.get("like_count"));
        long commentDelta = toLong(deltaMap.get("comment_count"));
        long collectDelta = toLong(deltaMap.get("collect_count"));

        // 如果全部都是0，说明没有有效增量
        if (viewDelta == 0 && likeDelta == 0 && commentDelta == 0 && collectDelta == 0) {
            // 空转，安全清理
            safeCleanUp(postId, deltaKey, 0, 0, 0, 0);
            return;
        }

        // 先从数据库中把帖子查出来
        Article article = articleService.getById(postId);
        if (article == null) {
            // 这篇帖子在 DB 里根本不存在，数据异常
            // 直接清理 delta 和 dirty，不再重试
            log.warn("[SyncOne] postId={} 在 DB 中不存在，清理脏数据", postId);
            redisTemplate.delete(deltaKey);
            redisTemplate.opsForSet().remove(RedisKeyConstants.POST_DIRTY_SET, String.valueOf(postId));
            return;
        }
        // 拿到帖子的发布时间
        LocalDateTime createTime = article.getCreateTime();

        // 计算热度分增量：阅读 x1, 点赞 x10, 评论 x5, 收藏 x5
        long scoreDelta = viewDelta + likeDelta * 10 + commentDelta * 5 + collectDelta * 5;
        // 引入时间衰减：帖子越旧，同样的互动带来的热度增量越小
        BigDecimal decayedScoreDelta = applyTimeDecay(scoreDelta, createTime);

        // ===== 第二步：更新到 MySQL 数据库 =====
        LambdaUpdateWrapper<ArticleStat> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(ArticleStat::getArticleId, postId);

        StringBuilder sqlBuilder = new StringBuilder();
        if (viewDelta != 0)
            sqlBuilder.append("view_count = GREATEST(0, view_count + ").append(viewDelta).append("),");
        if (likeDelta != 0)
            sqlBuilder.append("like_count = GREATEST(0, like_count + ").append(likeDelta).append("),");
        if (commentDelta != 0)
            sqlBuilder.append("comment_count = GREATEST(0, comment_count + ").append(commentDelta).append("),");
        if (collectDelta != 0)
            sqlBuilder.append("favorite_count = GREATEST(0, favorite_count + ").append(collectDelta).append("),");
        if (scoreDelta != 0)
            sqlBuilder.append("hot_score = GREATEST(0, hot_score + ")
                    .append(decayedScoreDelta.toPlainString())
                    .append(")");

        String sql = sqlBuilder.toString();
        if (sql.endsWith(",")) {
            sql = sql.substring(0, sql.length() - 1);
        }
        updateWrapper.setSql(sql);

        int rows = 0;
        try {
            rows = articleStatMapper.update(null, updateWrapper);
        } catch (Exception e) {
            log.error("[SyncOne] postId={} 落库更新失败，可能是加锁冲突，等待下次重试", postId, e);
            return;
        }

        // ===== 第三步：反向检查有效性 =====
        if (rows == 0) {
            // 影响行数为 0，说明这篇帖子在 DB 里根本不存在，数据异常
            // 直接清理 delta 和 dirty，不再重试
            log.warn("[SyncOne] postId={} 在 DB 中不存在，清理脏数据", postId);
            redisTemplate.delete(deltaKey);
            redisTemplate.opsForSet().remove(RedisKeyConstants.POST_DIRTY_SET, String.valueOf(postId));
            return;
        }

        // ===== 第四步：从 Redis 扣减已经落库的增量 =====
        safeCleanUp(postId, deltaKey, viewDelta, likeDelta, commentDelta, collectDelta);
    }

    private void safeCleanUp(Long postId, String deltaKey, long viewDelta, long likeDelta, long commentDelta,
                             long collectDelta) {
        // 使用 Pipeline 批量扣减并读取最新值
        List<Object> results = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            @SuppressWarnings("unchecked")
            public Object execute(RedisOperations operations) {
                if (viewDelta != 0)
                    operations.opsForHash().increment(deltaKey, "view_count", -viewDelta);
                if (likeDelta != 0)
                    operations.opsForHash().increment(deltaKey, "like_count", -likeDelta);
                if (commentDelta != 0)
                    operations.opsForHash().increment(deltaKey, "comment_count", -commentDelta);
                if (collectDelta != 0)
                    operations.opsForHash().increment(deltaKey, "collect_count", -collectDelta);

                // 扣减后顺便读取整个 Hash 检查是否全空了
                operations.opsForHash().entries(deltaKey);
                return null;
            }
        });

        if (results.isEmpty())
            return;

        // Pipeline 最后一条命令是 entries，我们拿它的返回值来判断
        Object lastResult = results.get(results.size() - 1);
        boolean deltaKeyEmpty = true;
        if (lastResult instanceof Map<?, ?> map) {
            for (Object value : map.values()) {
                if (toLong(value) != 0) {
                    deltaKeyEmpty = false;
                    break;
                }
            }
        }

        // ===== 第五步：根据扣减结果决定是否删除 delta key =====
        if (deltaKeyEmpty) {
            // 所有字段扣减后都恰好为 0
            // 说明同步期间没有任何新增量进来，可以安全删除 delta key，释放内存
            redisTemplate.delete(deltaKey);
            // 同时从脏数据桶里移除这个 postId（已经干净了）
            redisTemplate.opsForSet().remove(RedisKeyConstants.POST_DIRTY_SET, String.valueOf(postId));
            log.debug("[SyncOne] postId={} 同步完成，delta 已清理", postId);
        } else {
            // 扣减后还有剩余，说明同步期间有新增量进来
            // 保留 delta key，保留 dirty 标记，等下次定时任务继续同步
            log.debug("[SyncOne] postId={} 同步完成，期间有新增量，留待下次同步", postId);
        }
    }

    /**
     * 时间衰减公式：score * (1 / (1 + ageHours / 72))
     * 解释：以 72 小时为尺度，帖子越老，热度分增量越小。
     */
    private BigDecimal applyTimeDecay(long scoreDelta, LocalDateTime createTime) {
        if (scoreDelta == 0) {
            return BigDecimal.ZERO;
        }
        if (createTime == null) {
            return BigDecimal.valueOf(scoreDelta);
        }

        long ageHours = Math.max(0, ChronoUnit.HOURS.between(createTime, LocalDateTime.now()));
        BigDecimal hours = BigDecimal.valueOf(ageHours);
        BigDecimal decayFactor = BigDecimal.ONE
                .divide(BigDecimal.ONE.add(hours.divide(BigDecimal.valueOf(72), 6, RoundingMode.HALF_UP)),
                        6,
                        RoundingMode.HALF_UP);

        BigDecimal decayed = BigDecimal.valueOf(scoreDelta)
                .multiply(decayFactor)
                .setScale(6, RoundingMode.HALF_UP);

        // 避免因衰减过小被舍入成 0，导致有增量却无法体现在热度分上
        if (decayed.compareTo(BigDecimal.ZERO) == 0) {
            return scoreDelta > 0 ? new BigDecimal("0.000001") : new BigDecimal("-0.000001");
        }
        return decayed;
    }

}
