package com.yang.code.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.domain.entity.ArticleStat;
import com.yang.code.mapper.ArticleStatMapper;
import com.yang.code.service.ArticleStatService;
import jakarta.annotation.Resource;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.yang.code.common.utils.RedisTypeUtils.toDouble;
import static com.yang.code.common.utils.RedisTypeUtils.toLong;

/**
 * 文章统计服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class ArticleStatServiceImpl extends ServiceImpl<ArticleStatMapper, ArticleStat>
        implements ArticleStatService {

    private final ArticleStatMapper articleStatMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    @Resource
    private RedissonClient redissonClient;

    /**
     * 懒加载 把某篇文章的数据加载到redis里面  (防击穿、防穿透)
     *
     * @param articleId 文章id
     * @return Optional<ArticleStat>
     */
    @Override
    public Optional<ArticleStat> ensureArticleStatInRedis(Long articleId) {
        //1.首先去redis里面查询
        String redisKey = RedisKeyConstants.postStats(articleId); //正常情况下的key
        String emptyMarkerKey = RedisKeyConstants.postStatsNull(articleId);
        // 1. 快速命中缓存
        if (Boolean.TRUE.equals(redisTemplate.hasKey(emptyMarkerKey))) {
            return Optional.empty();  // 快速失败
        }
        if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
            return Optional.of(buildStatFromRedis(redisKey, articleId));
        }

        //3. 查不到的话 去mysql里面查询
        // 这里需要加锁  原因：以防多个线程都是找不到这篇文章的数据 然后都来mysql里面查找
        // 加分布式锁，防止并发时多个线程同时去DB查然后重复写Redis
        // 1. 获取分布式锁对象（此时还没加锁，只是声明了一把锁）

        RLock lock = redissonClient.getLock(RedisKeyConstants.lockPostStatsInit(articleId));
        try {
            // 2. 尝试加锁
            // 参数1：waitTime  = 2秒，最多等2秒，抢不到就放弃，不死等
            // 参数2：leaseTime = 30秒，抢到后锁最多持有30秒，到期自动释放（防止业务崩溃导致死锁）
            // 参数3：时间单位
            boolean acquired = lock.tryLock(2, 30, TimeUnit.SECONDS);
            if (!acquired) {
                // 没抢到锁，说明其他线程正在初始化这篇文章的统计数据
                // 没抢到锁的时候有几种常见的策略：
                //case1: 直接查询数据库  get
                //case2: 最大重试次数+每次休眠时间
                //todo 没抢到锁的时候的动作
                return Optional.ofNullable(articleStatMapper.selectById(articleId));
            }
            // 抢到了锁
            try {
                // Double Check：抢到锁后再检查一次，防止重复初始化
                if (Boolean.TRUE.equals(redisTemplate.hasKey(emptyMarkerKey))) {
                    return Optional.empty();  // 快速失败
                }
                if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
                    return Optional.of(buildStatFromRedis(redisKey, articleId));
                }
                // Redis 确认没有，从数据库加载统计数据
                ArticleStat stat = articleStatMapper.selectById(articleId);
                // 这篇文章的数据，数据库中也没有，就是真的没有！
                // 【防缓存穿透】如果数据库里压根没这篇文章
                if (stat == null) {
                    // 选择在 Redis 里存一个特殊的标记（如全是 0 的假对象），并设置 60 秒过期
                    // 设空标记（字符串 key），短期过期以防穿透
                    redisTemplate.opsForValue().set(emptyMarkerKey, "1", 60, TimeUnit.SECONDS);
                    return Optional.empty();
                }
                // 写入 Redis Hash
                Map<String, Object> map = new HashMap<>();
                map.put("like_count", toLong(stat.getLikeCount()));
                map.put("collect_count", toLong(stat.getFavoriteCount()));
                map.put("comment_count", toLong(stat.getCommentCount()));
                map.put("view_count", toLong(stat.getViewCount()));
                map.put("score", toDouble(stat.getHotScore()));
                redisTemplate.opsForHash().putAll(redisKey, map);
                redisTemplate.expire(redisKey, 7, TimeUnit.DAYS);
                return Optional.of(stat);
            } finally {
                // ✅ unlock 放在内层 finally，抢到锁才需要释放
                //     必须双重判断，不能直接 unlock()：
                //   - isLocked()：防止锁已经因为30秒到期被Redis自动删除
                //   - isHeldByCurrentThread()：防止锁过期后被其他线程抢走，误删别人的锁
                if (lock.isLocked() && lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            // 中断时降级查DB，保证本次请求有数据返回
            return Optional.ofNullable(articleStatMapper.selectById(articleId));
        }
    }


    private ArticleStat buildStatFromRedis(String key, Long articleId) {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
        ArticleStat stats = new ArticleStat();
        stats.setArticleId(articleId);
        stats.setLikeCount(toLong(entries.get("like_count")));
        stats.setFavoriteCount(toLong(entries.get("collect_count")));
        stats.setCommentCount(toLong(entries.get("comment_count")));
        stats.setViewCount(toLong(entries.get("view_count")));
        stats.setHotScore(BigDecimal.valueOf(toDouble(entries.get("score"))));
        return stats;
    }


    @Override
    public Optional<Map<Long, Map<String, Object>>> ensureArticleStatInRedis(List<Long> articleIdList) {
        if (articleIdList == null || articleIdList.isEmpty()) {
            return Optional.empty();
        }
        List<Long> idsList = articleIdList.stream().distinct().toList();
        List<String> emptyKeys = idsList.stream().map(RedisKeyConstants::postStatsNull).toList();

        // 3. 极速批量获取缓存与空值标记
        // 1. 批量查 Redis（Hash 无法用 multiGet，用 pipeline 批量 hGetAll）
        // 返回的size=idsList.size()  不存在的key的位置 对应存的是一个空的map {}
        List<Object> cachedList = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(@NonNull RedisOperations operations) {
                idsList.forEach(id ->
                        operations.opsForHash().entries(RedisKeyConstants.postStats(id))
                );
                return null;
            }
        });
        // 返回的size= idsList.size()  emptyFlagList 不可能为null 最极端的情况：元素全是null
        List<Object> emptyFlagList = redisTemplate.opsForValue().multiGet(emptyKeys);
        Map<Long, Map<String, Object>> result = new LinkedHashMap<>();
        List<Long> needLoadFromDb = new ArrayList<>();
        // 2. 区分命中 / 未命中
        for (int i = 0; i < idsList.size(); i++) {
            // 文章id
            Long id = idsList.get(i);
            Object cached = cachedList.get(i);
            // pipeline 返回的是 Map<Object, Object>
            if (cached instanceof Map<?, ?> map && !map.isEmpty()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typedMap = (Map<String, Object>) map;
                result.put(id, typedMap);
            } else if (emptyFlagList.get(i) != null) {
                // 这个是缓存击穿的场景
                result.put(id, null);
            } else {
                // 这个数据是真实存在的 但是redis里面过期了
                // 真正需要去 MySQL 捞取的数据
                needLoadFromDb.add(id);
            }
        }
        // 3. 未命中批量查 DB
        if (needLoadFromDb.isEmpty()) {
            return Optional.ofNullable(result);
        }

        // 批量查询 底层是null dbList的size 小于等于needLoadFromDb的size
        List<ArticleStat> dbList = articleStatMapper.selectBatchIds(needLoadFromDb);
        Map<Long, ArticleStat> dbMap = dbList.stream()
                .collect(Collectors.toMap(ArticleStat::getArticleId, Function.identity()));
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(@NonNull RedisOperations operations) {
                // 遍历大的 获取小的
                for (int i = 0; i < needLoadFromDb.size(); i++) {
                    Long id = needLoadFromDb.get(i);
                    ArticleStat articleStat = dbMap.get(id);
                    if (articleStat == null) {
                        // 数据库里真没有：打上空标记，短 TTL 防穿透
                        operations.opsForValue().set(RedisKeyConstants.postStatsNull(id), "1", 1, TimeUnit.MINUTES);
                        result.put(id, null);
                    } else {
                        // 数据库里有：正常写入缓存，长 TTL
                        Map<String, Object> map = new HashMap<>();
                        map.put("like_count", toLong(articleStat.getLikeCount()));
                        map.put("collect_count", toLong(articleStat.getFavoriteCount()));
                        map.put("comment_count", toLong(articleStat.getCommentCount()));
                        map.put("view_count", toLong(articleStat.getViewCount()));
                        map.put("score", toDouble(articleStat.getHotScore()));
                        operations.opsForHash().putAll(RedisKeyConstants.postStats(id), map);
                        operations.expire(RedisKeyConstants.postStats(id), 7, TimeUnit.DAYS); // ✅
                        result.put(id, map);
                    }
                }
                return null;
            }
        });
        return Optional.ofNullable(result);
    }
}
