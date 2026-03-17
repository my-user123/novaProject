package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.domain.entity.UserStat;
import com.yang.code.mapper.UserStatMapper;
import com.yang.code.service.UserStatService;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static com.yang.code.common.constant.RedisKeyConstants.LOCK_USER_STATS_INIT_PREFIX;
import static com.yang.code.common.utils.RedisTypeUtils.toInteger;

/**
 * 用户统计服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class UserStatServiceImpl extends ServiceImpl<UserStatMapper, UserStat> implements UserStatService {

    private final UserStatMapper userStatMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedissonClient redissonClient;

    @Override
    public void init(Long userId) {
        UserStat stat = new UserStat();
        stat.setUserId(userId);
        userStatMapper.insert(stat);
    }

    @Override
    public void incrFollower(Long userId, int delta) {
        userStatMapper.update(null, new LambdaUpdateWrapper<UserStat>()
                .eq(UserStat::getUserId, userId)
                .setSql("follower_count = follower_count + " + delta));
    }

    @Override
    public void incrFollowing(Long userId, int delta) {
        userStatMapper.update(null, new LambdaUpdateWrapper<UserStat>()
                .eq(UserStat::getUserId, userId)
                .setSql("following_count = following_count + " + delta));
    }

    @Override
    public void incrArticle(Long userId, int delta) {
        userStatMapper.update(null, new LambdaUpdateWrapper<UserStat>()
                .eq(UserStat::getUserId, userId)
                .setSql("article_count = article_count + " + delta));
    }


    /**
     * 缓存懒加载：确保 指定id用户的 数据在 Redis 中 (防击穿、防穿透)
     */
    @Override
    public Optional<UserStat> ensureUserStatsInRedis(Long userId) {
        // 1. 构建 Redis Key
        String redisKey = RedisKeyConstants.userStats(userId);
        String emptyMarkerKey = RedisKeyConstants.userStatsNull(userId);

        // 2. 尝试从缓存中获取
        if (Boolean.TRUE.equals(redisTemplate.hasKey(emptyMarkerKey))) {
            return Optional.empty();  // 快速失败
        }
        if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
            return Optional.of(buildUserStatFromRedis(redisKey, userId));
        }

        // 3. 不在缓存中，准备加锁
        // 获取分布式锁对象（此时还没加锁，只是声明了一把锁）
        RLock lock = redissonClient.getLock(LOCK_USER_STATS_INIT_PREFIX + userId);
        try {
            // 4. 尝试加锁
            // 参数1：waitTime=2秒 (最多等2秒，抢不到就放弃，不死等)
            // 参数2：leaseTime=30秒 (抢到后锁最多持有30秒，到期自动释放，防止业务崩溃导致死锁)
            // 参数3：时间单位
            boolean acquired = lock.tryLock(2, 30, TimeUnit.SECONDS);

            if (!acquired) {
                // todo 更新：没抢到锁的时候的策略
                // 说明其他线程正在初始化这个所需要的数据
                // 策略：休眠后自旋重试。
                Thread.sleep(50);
                return ensureUserStatsInRedis(userId);
            }
            // 抢到了锁
            try {
                // Double Check：抢到锁后再检查一次，防止重复初始化/加载
                if (Boolean.TRUE.equals(redisTemplate.hasKey(emptyMarkerKey))) {
                    return Optional.empty();  // 快速失败
                }
                if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
                    return Optional.of(buildUserStatFromRedis(redisKey, userId));
                }
                // Redis 确认没有，从数据库加载统计数据
                UserStat dbData = this.getBaseMapper().selectById(userId);
                // 【防缓存穿透】 如果数据库里也没有的话
                if (dbData == null) {
                    // 选择在 Redis 里存一个特殊的标记，空标记不能永久存，设 60 秒过期
                    redisTemplate.opsForValue().set(emptyMarkerKey, "1", 60, TimeUnit.SECONDS);
                    return Optional.empty();
                }
                Map<String, Object> map = new HashMap<>();
                // 作品数
                Integer articleCount = dbData.getArticleCount();
                // 关注数
                Integer followingCount = dbData.getFollowingCount();
                // 粉丝数
                Integer fansCount = dbData.getFansCount();
                // 获得点赞数
                Integer likeReceivedCount = dbData.getLikeReceivedCount();
                Integer mutualFollowCount = dbData.getMutualFollowCount();
                map.put("article_count", articleCount);
                map.put("following_count", followingCount);
                map.put("fans_count", fansCount);
                map.put("like_received_count", likeReceivedCount);
                map.put("mutual_follow_count", mutualFollowCount);
                // 写入 Redis
                redisTemplate.opsForHash().putAll(redisKey, map);
                return Optional.of(dbData);
            } finally {
                // 9. 双重检查释放锁
                if (lock.isLocked() && lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            // 中断时降级查DB，保证本次请求有数据返回
            return Optional.ofNullable(this.getById(userId));
        }
    }

    private UserStat buildUserStatFromRedis(String key, Long userId) {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
        UserStat stats = new UserStat();
        stats.setUserId(userId);
        stats.setArticleCount(toInteger(entries.get("article_count")));
        stats.setFollowingCount(toInteger(entries.get("following_count")));
        stats.setFansCount(toInteger(entries.get("fans_count")));
        stats.setLikeReceivedCount(toInteger(entries.get("like_received_count")));
        stats.setMutualFollowCount(toInteger(entries.get("mutual_follow_count")));
        return stats;
    }

}
