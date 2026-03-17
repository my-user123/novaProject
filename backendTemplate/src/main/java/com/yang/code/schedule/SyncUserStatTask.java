package com.yang.code.schedule;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.domain.entity.UserStat;
import com.yang.code.mapper.UserStatMapper;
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

import static com.yang.code.common.utils.RedisTypeUtils.toLong;

/**
 * 用户统计数据定时同步任务
 * 将 Redis 中的高并发用户增量数据刷入 MySQL
 *
 * @author yang
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncUserStatTask {

    private final RedisTemplate<String, Object> redisTemplate;
    private final UserStatMapper userStatMapper;
    private final RedissonClient redissonClient;

    /**
     * 每5分钟执行一次
     */
    @Scheduled(cron = "0 0/5 * * * ?")
    public void syncUserStats() {
        // 分布式任务锁：多实例时确保同一时间只有一个节点执行
        RLock lock = redissonClient.getLock(RedisKeyConstants.LOCK_SYNC_USER_STAT_TASK);
        boolean isLocked = false;
        try {
            isLocked = lock.tryLock(0, 10, TimeUnit.MINUTES);
            if (!isLocked) {
                log.info("[SyncUserStatTask] 未获取到分布式锁，当前节点跳过执行");
                return;
            }
            log.info("[SyncUserStatTask] 开始同步用户增量统计数据...");

            // 每批最多拉取 200 个脏用户
            int batchSize = 200;
            // 最多循环 5 批：单轮理论上最多处理约 1000 个 userId
            // 如果脏桶超过 1000，不会丢失，剩余的会留在脏桶里等下一轮继续处理
            for (int i = 0; i < 5; i++) {
                // randomMembers 是抽样读取，不会从集合中弹出元素
                // 真正移除脏标记发生在后续处理成功之后
                List<Object> dirtyUserIds = redisTemplate.opsForSet().randomMembers(
                        RedisKeyConstants.USER_DIRTY_SET,
                        batchSize);

                if (CollectionUtils.isEmpty(dirtyUserIds)) {
                    log.info("[SyncUserStatTask] 用户脏数据桶为空，当前同步完成");
                    break;
                }

                for (Object rawUserId : dirtyUserIds) {
                    processOneUser(toLong(rawUserId));
                }
            }
            log.info("[SyncUserStatTask] 用户统计数据同步任务阶段性结束");
        } catch (InterruptedException e) {
            log.error("[SyncUserStatTask] 获取锁被中断", e);
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("[SyncUserStatTask] 同步过程中发生系统异常", e);
        } finally {
            // 只有当前线程持有锁时才释放，避免误释放
            if (isLocked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void processOneUser(Long userId) {
        String deltaKey = RedisKeyConstants.userDelta(userId);

        // 读取该用户当前累计的增量字段
        Map<Object, Object> deltaMap = redisTemplate.opsForHash().entries(deltaKey);
        if (CollectionUtils.isEmpty(deltaMap)) {
            redisTemplate.delete(deltaKey);
            // 脏桶有 userId 但 delta 为空：通常是并发下被其他流程清理，顺手移除脏标记
            redisTemplate.opsForSet().remove(RedisKeyConstants.USER_DIRTY_SET, String.valueOf(userId));
            return;
        }

        long articleDelta = toLong(deltaMap.get("article_count"));
        long followingDelta = toLong(deltaMap.get("following_count"));
        long fansDelta = toLong(deltaMap.get("fans_count"));
        long likeReceivedDelta = toLong(deltaMap.get("like_received_count"));
        long mutualFollowDelta = toLong(deltaMap.get("mutual_follow_count"));

        if (articleDelta == 0 && followingDelta == 0 && fansDelta == 0 && likeReceivedDelta == 0
                && mutualFollowDelta == 0) {
            // 全是 0，直接执行安全清理
            safeCleanUp(userId, deltaKey, 0, 0, 0, 0, 0);
            return;
        }

        LambdaUpdateWrapper<UserStat> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(UserStat::getUserId, userId);

        StringBuilder sqlBuilder = new StringBuilder();
        if (articleDelta != 0)
            sqlBuilder.append("article_count = GREATEST(0, article_count + ").append(articleDelta).append("),");
        if (followingDelta != 0)
            sqlBuilder.append("following_count = GREATEST(0, following_count + ").append(followingDelta).append("),");
        if (fansDelta != 0)
            sqlBuilder.append("fans_count = GREATEST(0, fans_count + ").append(fansDelta).append("),");
        if (likeReceivedDelta != 0)
            sqlBuilder.append("like_received_count = GREATEST(0, like_received_count + ").append(likeReceivedDelta)
                    .append("),");
        if (mutualFollowDelta != 0)
            sqlBuilder.append("mutual_follow_count = GREATEST(0, mutual_follow_count + ").append(mutualFollowDelta)
                    .append(")");

        String sql = sqlBuilder.toString();
        if (sql.endsWith(",")) {
            sql = sql.substring(0, sql.length() - 1);
        }
        updateWrapper.setSql(sql);

        int rows = 0;
        try {
            // 通过“字段 = 字段 + 增量”原子更新落库，避免并发覆盖
            rows = userStatMapper.update(null, updateWrapper);
        } catch (Exception e) {
            // 落库失败不清理 delta，留给下一轮重试
            log.error("[SyncUserStat] userId={} 落库更新失败", userId, e);
            return;
        }

        if (rows == 0) {
            // DB 不存在该统计行：继续重试没有意义，清理脏数据防止死循环
            log.warn("[SyncUserStat] userId={} 在 DB 中不存在，清理脏数据", userId);
            redisTemplate.delete(deltaKey);
            redisTemplate.opsForSet().remove(RedisKeyConstants.USER_DIRTY_SET, String.valueOf(userId));
            return;
        }

        // 落库成功后，按“本次已落库的增量”反向扣减 Redis
        safeCleanUp(userId, deltaKey, articleDelta, followingDelta, fansDelta, likeReceivedDelta, mutualFollowDelta);
    }

    private void safeCleanUp(Long userId,
                             String deltaKey,
                             long articleDelta,
                             long followingDelta,
                             long fansDelta,
                             long likeReceivedDelta,
                             long mutualFollowDelta) {
        // pipeline:减少 Redis 往返开销
        List<Object> results = redisTemplate.executePipelined(new SessionCallback<Object>() {
            // 发出的每一条 Redis 命令都会有一个返回结果，
            // 按发送顺序放进 返回的 results 列表。
            @Override
            @SuppressWarnings("unchecked")
            public Object execute(RedisOperations operations) {
                // increment 命令，返回值：这一列变化（可能是增，可能是减）后的新的值
                if (articleDelta != 0)
                    operations.opsForHash().increment(deltaKey, "article_count", -articleDelta);
                if (followingDelta != 0)
                    operations.opsForHash().increment(deltaKey, "following_count", -followingDelta);
                if (fansDelta != 0)
                    operations.opsForHash().increment(deltaKey, "fans_count", -fansDelta);
                if (likeReceivedDelta != 0)
                    operations.opsForHash().increment(deltaKey, "like_received_count", -likeReceivedDelta);
                if (mutualFollowDelta != 0)
                    operations.opsForHash().increment(deltaKey, "mutual_follow_count", -mutualFollowDelta);

                // 查询
                operations.opsForHash().entries(deltaKey);
                return null;
            }
        });

        if (results.isEmpty())
            return;

        // pipeline 最后一条是 entries(deltaKey)，用它判断扣减后是否还有剩余增量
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


        if (deltaKeyEmpty) {
            // 全部归零：删除 deltaKey，并从脏桶移除该用户
            redisTemplate.delete(deltaKey);
            redisTemplate.opsForSet().remove(RedisKeyConstants.USER_DIRTY_SET, String.valueOf(userId));
            log.debug("[SyncUserStat] userId={} 同步完成，delta 已清理", userId);
        } else {
            // 有新增量并发写入：保留到下一轮继续同步
            log.debug("[SyncUserStat] userId={} 同步完成，期间有新增量，留待下次同步", userId);
        }
    }
}
