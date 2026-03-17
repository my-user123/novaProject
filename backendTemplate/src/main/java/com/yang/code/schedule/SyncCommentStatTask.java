package com.yang.code.schedule;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.domain.entity.CommentStat;
import com.yang.code.mapper.CommentStatMapper;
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

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 评论统计数据定时同步任务
 * 将 Redis 中的高并发评论增量数据慢慢刷入 MySQL
 *
 * @author yang
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncCommentStatTask {

    private final RedisTemplate<String, Object> redisTemplate;
    private final CommentStatMapper commentStatMapper;
    private final RedissonClient redissonClient;

    /**
     * 每5分钟执行一次
     */
    @Scheduled(cron = "0 0/5 * * * ?")
    public void syncCommentStats() {
        RLock lock = redissonClient.getLock(RedisKeyConstants.LOCK_SYNC_COMMENT_STAT_TASK);
        boolean isLocked = false;
        try {
            isLocked = lock.tryLock(0, 10, TimeUnit.MINUTES);
            if (!isLocked) {
                log.info("[SyncCommentStatTask] 未获取到分布式锁，当前节点跳过执行");
                return;
            }
            log.info("[SyncCommentStatTask] 开始同步评论增量统计数据...");

            int batchSize = 200;
            for (int i = 0; i < 5; i++) {
                List<Object> dirtyCommentIds = redisTemplate.opsForSet()
                        .randomMembers(RedisKeyConstants.COMMENT_DIRTY_SET, batchSize);

                if (CollectionUtils.isEmpty(dirtyCommentIds)) {
                    log.info("[SyncCommentStatTask] 评论脏数据桶为空，当前同步完成");
                    break;
                }

                for (Object rawCommentId : dirtyCommentIds) {
                    processOneComment(Long.valueOf(rawCommentId.toString()));
                }
            }
            log.info("[SyncCommentStatTask] 评论统计数据同步任务阶段性结束");
        } catch (InterruptedException e) {
            log.error("[SyncCommentStatTask] 获取锁被中断", e);
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("[SyncCommentStatTask] 同步过程中发生系统异常", e);
        } finally {
            if (isLocked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void processOneComment(Long commentId) {
        String deltaKey = RedisKeyConstants.commentDelta(commentId);

        // ===== 第一步：读取当前的增量数据 =====
        Map<Object, Object> deltaMap = redisTemplate.opsForHash().entries(deltaKey);
        if (CollectionUtils.isEmpty(deltaMap)) {
            // 没有增量数据了，可能处理完了，直接把它从脏桶剔除
            redisTemplate.opsForSet().remove(RedisKeyConstants.COMMENT_DIRTY_SET, String.valueOf(commentId));
            return;
        }

        // 解析各个维度的增量
        long likeDelta = parseLong(deltaMap.get("like_count"));
        long responseDelta = parseLong(deltaMap.get("response_count"));

        // 如果全部都是0，说明没有有效增量
        if (likeDelta == 0 && responseDelta == 0) {
            safeCleanUp(commentId, deltaKey, 0, 0);
            return;
        }

        // 评论热度分：点赞x5，回复x10
        long scoreDelta = likeDelta * 5 + responseDelta * 10;

        // ===== 第二步：更新到 MySQL 数据库 =====
        LambdaUpdateWrapper<CommentStat> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(CommentStat::getCommentId, commentId);

        StringBuilder sqlBuilder = new StringBuilder();
        if (likeDelta != 0)
            sqlBuilder.append("like_count = GREATEST(0, like_count + ").append(likeDelta).append("),");
        if (responseDelta != 0)
            sqlBuilder.append("response_count = GREATEST(0, response_count + ").append(responseDelta).append("),");
        if (scoreDelta != 0)
            sqlBuilder.append("hot_score = GREATEST(0, hot_score + ").append(scoreDelta).append(")");

        String sql = sqlBuilder.toString();
        if (sql.endsWith(",")) {
            sql = sql.substring(0, sql.length() - 1);
        }
        updateWrapper.setSql(sql);

        int rows = 0;
        try {
            rows = commentStatMapper.update(null, updateWrapper);
        } catch (Exception e) {
            log.error("[SyncCommentOne] commentId={} 落库更新失败等待重试", commentId, e);
            return;
        }

        // ===== 第三步：反向检查有效性 =====
        if (rows == 0) {
            log.warn("[SyncCommentOne] commentId={} 在 DB 中不存在，清理脏数据", commentId);
            redisTemplate.delete(deltaKey);
            redisTemplate.opsForSet().remove(RedisKeyConstants.COMMENT_DIRTY_SET, String.valueOf(commentId));
            return;
        }

        // ===== 第四步：从 Redis 扣减已经落库的增量 =====
        safeCleanUp(commentId, deltaKey, likeDelta, responseDelta);
    }

    private void safeCleanUp(Long commentId, String deltaKey, long likeDelta, long responseDelta) {
        List<Object> results = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            @SuppressWarnings("unchecked")
            public Object execute(RedisOperations operations) {
                if (likeDelta != 0)
                    operations.opsForHash().increment(deltaKey, "like_count", -likeDelta);
                if (responseDelta != 0)
                    operations.opsForHash().increment(deltaKey, "response_count", -responseDelta);

                operations.opsForHash().entries(deltaKey);
                return null;
            }
        });

        if (results.isEmpty())
            return;

        Object lastResult = results.get(results.size() - 1);
        boolean deltaKeyEmpty = true;
        if (lastResult instanceof Map<?, ?> map) {
            for (Object value : map.values()) {
                if (parseLong(value) != 0) {
                    deltaKeyEmpty = false;
                    break;
                }
            }
        }

        // ===== 第五步：根据扣减结果决定是否删除 delta key =====
        if (deltaKeyEmpty) {
            redisTemplate.delete(deltaKey);
            redisTemplate.opsForSet().remove(RedisKeyConstants.COMMENT_DIRTY_SET, String.valueOf(commentId));
            log.debug("[SyncCommentOne] commentId={} 同步完成，delta 已清理", commentId);
        } else {
            log.debug("[SyncCommentOne] commentId={} 同步完成，期间有新增量", commentId);
        }
    }

    private long parseLong(Object obj) {
        if (obj == null)
            return 0L;
        try {
            return Long.parseLong(obj.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
