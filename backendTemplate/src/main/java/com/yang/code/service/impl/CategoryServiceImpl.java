package com.yang.code.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.entity.Category;
import com.yang.code.mapper.CategoryMapper;
import com.yang.code.service.CategoryService;
import jakarta.annotation.PostConstruct;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 分类服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl extends
        ServiceImpl<CategoryMapper, Category> implements CategoryService {

    private final CategoryMapper categoryMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedissonClient redissonClient;


    // 依赖注入完成后才执行 所以不会有空指针
    @PostConstruct
    public void init() {
        loadCategoryInfo2Redis();
    }

    @Override
    public List<Category> listAll() {
        return categoryMapper.selectList(null);
    }

    @Override
    public void create(Category category) {
        categoryMapper.insert(category);
    }

    @Override
    public void update(Category category) {
        categoryMapper.updateById(category);
    }

    @Override
    public void delete(Long id) {
        categoryMapper.deleteById(id);
    }

    public Map<Long, String> getCategoryNamesByIds(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 1. 去重并保持顺序 去重不怕 因为后面我们返回的map里面能根据id去get
        List<Long> ids = categoryIds.stream().distinct().toList();

        // 2. 组织 Redis key 列表
        List<String> redisKeys = ids.stream().map(RedisKeyConstants::categoryInfo).toList();
        List<String> emptyKeys = ids.stream().map(id -> RedisKeyConstants.categoryInfo(id) + ":null:").toList();

        // 3. 极速批量获取缓存与空值标记
        List<Object> cachedList = redisTemplate.opsForValue().multiGet(redisKeys);
        List<Object> emptyFlagList = redisTemplate.opsForValue().multiGet(emptyKeys);

        Map<Long, String> result = new LinkedHashMap<>(); // 保持输入顺序
        List<Long> needLoadFromDb = new ArrayList<>();

        // 4. 游刃有余地处理命中与未命中
        for (int i = 0; i < ids.size(); i++) {
            Long id = ids.get(i);
            Object cached = cachedList.get(i);
            Object emptyFlag = emptyFlagList.get(i);
            if (cached instanceof Category c) {
                result.put(id, c.getName());
            } else if (emptyFlag != null) {
                // 命中防穿透的空标记，直接跳过，既不查库也不报错
                result.put(id, null);
            } else {
                // 真正需要去 MySQL 捞取的数据
                needLoadFromDb.add(id);
            }
        }

        // 5. 如果全从 Redis 拿到了，直接优雅返回
        if (needLoadFromDb.isEmpty()) {
            return result;
        }

        // 6. 只有一次数据库网络 IO：批量 IN 查询
        List<Category> dbList = categoryMapper.selectBatchIds(needLoadFromDb);
        // 这里，调用selectBatchIds 返回一个List<> 不可能为null  但是长度可能是0  这个不会用null去占位置
        // dbList 为空时，stream().collect() 本来就返回空 Map，不需要判断
        Map<Long, Category> dbMap =
                dbList.stream().collect(Collectors.toMap(Category::getId, Function.identity()));
        // 7. 只有一次 Redis 写入网络 IO：用 Pipeline 批量回写缓存与空标记
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(@NonNull RedisOperations operations) {
                for (Long id : needLoadFromDb) {
                    Category cat = dbMap.get(id);
                    if (cat == null) {
                        // 数据库里真没有：打上空标记，短 TTL 防穿透
                        operations.opsForValue().set(RedisKeyConstants.categoryInfo(id) + ":null:", "1", 1, TimeUnit.MINUTES);
                        result.put(id, null);
                    } else {
                        // 数据库里有：正常写入缓存，长 TTL
                        operations.opsForValue().set(RedisKeyConstants.categoryInfo(id), cat, 7, TimeUnit.DAYS);
                        result.put(id, cat.getName());
                    }
                }
                return null;
            }
        });
        return result;
    }


    @Override
    public String getCategoryNameById(Long categoryId) {
        if (categoryId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }
        // 先从redis里面查询
        String redisKey = RedisKeyConstants.categoryInfo(categoryId);
        String emptyRedisKeyFlag = redisKey + ":null:";
        // 检查空值标记（防缓存穿透）
        if (Boolean.TRUE.equals(redisTemplate.hasKey(emptyRedisKeyFlag))) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "查找的分类不存在");
        }
        Object data = redisTemplate.opsForValue().get(redisKey);
        if (data instanceof Category category) {
            return category.getName();
        }
        // 没有命中 就去mysql中查询 并且加入到redis中
        // 缓存未命中，准备加分布式锁防击穿
        RLock lock = redissonClient.getLock("lock:category:init:" + categoryId);
        try {
            // 尝试加锁
            // 参数1：waitTime=2秒 (最多等2秒，抢不到就放弃，不死等)
            // 参数2：leaseTime=30秒 (抢到后锁最多持有30秒，到期自动释放，防止业务崩溃导致死锁)
            // 参数3：时间单位
            boolean acquired = lock.tryLock(2, 30, TimeUnit.SECONDS);
            if (!acquired) {
                // todo 没抢到锁的时候的action是什么
                // 没抢到锁，说明别的线程正在查数据库。为了保证当前请求不报错，降级查一次数据库
                Category dbCategory = categoryMapper.selectById(categoryId);
                return dbCategory != null ? dbCategory.getName() : "未知分类";
            }
            // 抢到了锁，执行 Double Check (双重检查)
            try {
                if (Boolean.TRUE.equals(redisTemplate.hasKey(emptyRedisKeyFlag))) {
                    throw new CustomException(ResultCode.NOT_FOUND.getCode(), "查找的分类不存在");
                }
                // 优化：同样直接 get
                Object checkData = redisTemplate.opsForValue().get(redisKey);
                if (checkData instanceof Category checkCategory) {
                    return checkCategory.getName();
                }
                // Redis 确认没有，从数据库加载统计数据
                Category category = categoryMapper.selectById(categoryId);
                if (category == null) {
                    // 查不到，写入空标记，防穿透
                    redisTemplate.opsForValue().set(emptyRedisKeyFlag, "1", 1, TimeUnit.MINUTES);
                    throw new CustomException(ResultCode.NOT_FOUND.getCode(), "查找的分类不存在");
                }
                // 查到了，回写缓存
                redisTemplate.opsForValue().set(redisKey, category, 7, TimeUnit.DAYS);
                return category.getName();
            } finally {
                // 双重检查释放锁
                if (lock.isLocked() && lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            // 中断时降级查DB，保证本次请求有数据返回
            Category fallbackCategory = categoryMapper.selectById(categoryId);
            return fallbackCategory != null ? fallbackCategory.getName() : "未知分类";
        }
    }


    /**
     * 懒加载模式 将分类信息加载进redis中
     */
    @Override
    public void loadCategoryInfo2Redis() {
        //1.检查redis中有没有分类信息
        List<Category> categories = listAll();
        if (categories == null || categories.isEmpty()) return;
        Map<Long, Category> categoryMap = categories.stream().collect(Collectors.toMap(Category::getId, u -> u));
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(@NonNull RedisOperations operations) {
                categoryMap.forEach((id, category) -> {
                    String key = RedisKeyConstants.categoryInfo(id);
                    operations.opsForValue().setIfAbsent(key, category, 7, TimeUnit.DAYS);
                });
                return null;
            }
        });
    }
}
