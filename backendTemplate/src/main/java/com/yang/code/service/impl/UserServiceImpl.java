package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.MyProfileDTO;
import com.yang.code.domain.dto.UserProfileDTO;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.entity.UserStat;
import com.yang.code.domain.vo.*;
import com.yang.code.mapper.ArticleMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.service.*;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

import static com.yang.code.common.utils.RedisTypeUtils.toLong;

/**
 * 用户服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final UserStatService userStatService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final UserBlockService userBlockService;
    private final UserFollowService userFollowService;
    private final ArticleStatService articleStatService;
    private final CategoryService categoryService;
    private final RedissonClient redissonClient;
    private final ArticleMapper articleMapper;
    // 注入自定义线程池
    @Resource(name = "asyncPool") // 按名字注入
    private Executor asyncPool;

    @Override
    public Optional<User> ensureUserInfoInRedis(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        // 1. 查真实缓存
        Object cachedObj = redisTemplate.opsForValue().get(RedisKeyConstants.userInfo(userId));
        if (cachedObj instanceof User user) {
            return Optional.of(user);
        }

        // 2. 查防穿透的空标记
        Object nullFlag = redisTemplate.opsForValue().get(RedisKeyConstants.userInfoNull(userId));
        if (nullFlag != null) {
            return Optional.empty(); // 确认为无数据（缓存防穿透）
        }

        // 3. 上分布式锁，防止缓存击穿
        RLock lock = redissonClient.getLock(RedisKeyConstants.lockUserInfoInit(userId));
        try {
            boolean isLocked = lock.tryLock(3, 10, java.util.concurrent.TimeUnit.SECONDS);
            if (!isLocked) {
                // 没拿到锁，睡一会儿再查一次缓存
                Thread.sleep(50);
                return ensureUserInfoInRedis(userId);
            }

            // 4. 双重检查 (Double Check)
            cachedObj = redisTemplate.opsForValue().get(RedisKeyConstants.userInfo(userId));
            if (cachedObj instanceof User user) {
                return Optional.of(user);
            }
            nullFlag = redisTemplate.opsForValue().get(RedisKeyConstants.userInfoNull(userId));
            if (nullFlag != null) {
                return Optional.empty();
            }

            // 5. 查数据库
            User user = this.getById(userId);
            if (user == null) {
                // 解决缓存穿透：存入空标记，短过期时间
                redisTemplate.opsForValue().set(RedisKeyConstants.userInfoNull(userId), "1", 2,
                        java.util.concurrent.TimeUnit.MINUTES);
                return Optional.empty();
            }

            // 6. 脱敏并存入真实缓存，12小时过期
            user.setPassword(null);
            user.setDeleted(null);
            redisTemplate.opsForValue().set(RedisKeyConstants.userInfo(userId), user, 12,
                    java.util.concurrent.TimeUnit.HOURS);

            return Optional.of(user);

        } catch (InterruptedException e) {
            log.error("获取用户信息缓存锁失败", e);
            Thread.currentThread().interrupt();
            throw new CustomException("获取用户信息失败，请稍后重试");
        } finally {
            if (lock.isLocked() && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    public DraftAndPrivateVO myDrafts(MyProfileDTO myProfileDTO) {
        return myPrivatesOrDrafts(myProfileDTO, false, true);
    }

    @Override
    public DraftAndPrivateVO myPrivates(MyProfileDTO myProfileDTO) {
        return myPrivatesOrDrafts(myProfileDTO, true, false);
    }

    private DraftAndPrivateVO myPrivatesOrDrafts(MyProfileDTO myProfileDTO, boolean myPrivate, boolean myDrafts) {
        Integer pageNum = myProfileDTO.getPageNum();
        Integer pageSize = myProfileDTO.getPageSize();
        Long currentUserId = SecurityUtils.getCurrentUserId();

        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                // 状态=1 表示是作品
                .eq(myPrivate, Article::getStatus, 1)
                .eq(myDrafts, Article::getStatus, 0)
                // 文章的作者 是当前的作者
                .eq(Article::getAuthorId, currentUserId)
                // 私密属性
                .eq(Article::getIsPublic, 0)
                .orderByDesc(Article::getCreateTime);
        Page<Article> page = articleMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        long pages = page.getPages();
        // 文章列表
        List<Article> records = page.getRecords();
        long total = page.getTotal();
        long current = page.getCurrent();
        List<ProfileSimpleArticleVO> articleVOList = new ArrayList<>();
        if (!records.isEmpty()) {
            List<Long> articleIds = records.stream().map(Article::getId).toList();
            Map<Long, String> categoryNamesByIds = categoryService
                    .getCategoryNamesByIds(records.stream().map(Article::getCategoryId).toList());
            Map<Long, Map<String, Object>> articleStatMap =
                    articleStatService.ensureArticleStatInRedis(articleIds)
                            .orElse(Collections.emptyMap());

            for (Article record : records) {
                ProfileSimpleArticleVO vo = new ProfileSimpleArticleVO();
                vo.setId(record.getId());
                vo.setTitle(record.getTitle());
                vo.setCoverUrl(record.getCoverUrl());
                vo.setSummary(record.getSummary());
                vo.setAuthorId(record.getAuthorId());
                vo.setCreateTime(record.getCreateTime());
                vo.setReadTime(record.getReadTime());
                vo.setIsTop(record.getIsTop());
                vo.setCategoryId(record.getCategoryId());
                vo.setWorkspaceId(record.getWorkspaceId());
                vo.setCategoryName(categoryNamesByIds.get(record.getCategoryId()));
                Map<String, Object> statMap = articleStatMap.get(record.getId());
                vo.setLikeCount(!statMap.isEmpty() ? toLong(statMap.get("like_count")) : 0);
                vo.setViewCount(!statMap.isEmpty() ? toLong(statMap.get("view_count")) : 0);
                vo.setCollectCount(!statMap.isEmpty() ? toLong(statMap.get("collect_count")) : 0);
                vo.setCommentCount(!statMap.isEmpty() ? toLong(statMap.get("comment_count")) : 0);
                articleVOList.add(vo);
            }
        }
        DraftAndPrivateVO draftAndPrivateVO = new DraftAndPrivateVO();
        draftAndPrivateVO.setArticleList(articleVOList);
        draftAndPrivateVO.setTotal(total);
        draftAndPrivateVO.setCurrent(current);
        draftAndPrivateVO.setPages(pages);
        return draftAndPrivateVO;
    }

    /**
     * 抽取出的核心底层方法：仅构建公共的 BaseProfileVO
     *
     * @param onlyPublic 是否只查询公开文章 (别人看传 true，自己看传 false)
     */
    private BaseProfileVO buildBaseProfile(Long targetUserId, Integer pageNum, Integer pageSize, boolean onlyPublic) {
        // 1. 启动公共的 3 个并发任务
        CompletableFuture<User> userCf = CompletableFuture.supplyAsync(
                () -> ensureUserInfoInRedis(targetUserId).orElseThrow(()
                        -> new CustomException("用户不存在")), asyncPool);

        CompletableFuture<Page<Article>> pageCf = CompletableFuture.supplyAsync(
                () -> {
                    LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                            // 状态=1 表示已经发布
                            .eq(Article::getStatus, 1)
                            // 文章的作者 是当前的作者
                            .eq(Article::getAuthorId, targetUserId)
                            .orderByDesc(Article::getCreateTime);
                    if (onlyPublic) {
                        // 如果是公开 只展示公开文章
                        wrapper.eq(Article::getIsPublic, 1);
                    }
                    // 否则的话 不加这个条件 则查出来：这个作者的文章（已经发布的，包括私密和公开的）
                    return articleMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
                }, asyncPool);

        CompletableFuture<UserStat> userStatCf = CompletableFuture.supplyAsync(
                () -> userStatService.ensureUserStatsInRedis(targetUserId)
                        .orElseThrow(() -> new CustomException("用户不存在")),
                asyncPool);

        // 2. 等待公共任务完成
        CompletableFuture.allOf(userCf, pageCf, userStatCf).join();

        // 3. 处理文章列表及 Redis 点赞浏览量
        Page<Article> page = pageCf.join();
        List<Article> records = page.getRecords();
        List<ProfileSimpleArticleVO> articleVOList = new ArrayList<>();

        if (!records.isEmpty()) {
            List<Long> articleIds = records.stream().map(Article::getId).toList();
            Map<Long, String> categoryNamesByIds = categoryService
                    .getCategoryNamesByIds(records.stream().map(Article::getCategoryId).toList());
            Map<Long, Map<String, Object>> articleStatMap =
                    articleStatService.ensureArticleStatInRedis(articleIds)
                            .orElse(Collections.emptyMap());

            for (Article record : records) {
                ProfileSimpleArticleVO vo = new ProfileSimpleArticleVO();
                vo.setId(record.getId());
                vo.setTitle(record.getTitle());
                vo.setCoverUrl(record.getCoverUrl());
                vo.setSummary(record.getSummary());
                vo.setAuthorId(record.getAuthorId());
                vo.setCreateTime(record.getCreateTime());
                vo.setReadTime(record.getReadTime());
                vo.setIsTop(record.getIsTop());
                vo.setCategoryId(record.getCategoryId());
                vo.setWorkspaceId(record.getWorkspaceId());
                vo.setCategoryName(categoryNamesByIds.get(record.getCategoryId()));
                Map<String, Object> statMap = articleStatMap.get(record.getId());
                vo.setLikeCount(!statMap.isEmpty() ? toLong(statMap.get("like_count")) : 0);
                vo.setViewCount(!statMap.isEmpty() ? toLong(statMap.get("view_count")) : 0);
                vo.setCollectCount(!statMap.isEmpty() ? toLong(statMap.get("collect_count")) : 0);
                vo.setCommentCount(!statMap.isEmpty() ? toLong(statMap.get("comment_count")) : 0);
                articleVOList.add(vo);
            }
        }

        // 4. 组装并返回基础 VO
        User user = userCf.join();
        UserStat userStat = userStatCf.join();

        BaseProfileVO baseVO = new BaseProfileVO();
        baseVO.setArticleList(articleVOList);
        baseVO.setTotal(page.getTotal());
        baseVO.setCurrent(page.getCurrent());
        baseVO.setPages(page.getPages());
        baseVO.setId(targetUserId);
        baseVO.setUsername(user.getUsername());
        baseVO.setAvatar(user.getAvatar());
        baseVO.setBio(user.getBio());
        baseVO.setLikeReceivedCount(userStat.getLikeReceivedCount());
        baseVO.setFollowingCount(userStat.getFollowingCount());
        baseVO.setFansCount(userStat.getFansCount());
        baseVO.setArticleCount(userStat.getArticleCount());
        baseVO.setMutualFollowCount(userStat.getMutualFollowCount());

        return baseVO;
    }

    @Override
    public UserProfileVO profile(UserProfileDTO userProfileDTO) {
        Long targetUserId = userProfileDTO.getTargetUserId();
        boolean authenticated = SecurityUtils.isAuthenticated();
        Long currentUserId = SecurityUtils.isAuthenticated() ? SecurityUtils.getCurrentUserId() : null;

        // 1. 启动差异化任务：查社交关系
        CompletableFuture<Map<String, Boolean>> socialCf = CompletableFuture.supplyAsync(() -> {
            Map<String, Boolean> map = new HashMap<>();
            if (!authenticated) {
                map.put("iFollowU", false);
                map.put("uFollowI", false);
                map.put("iBlockU", false);
                map.put("uBlockI", false);
                return map;
            }
            boolean iBlockU = userBlockService.checkIsBlocked(currentUserId, targetUserId);
            boolean uBlockI = userBlockService.checkIsBlocked(targetUserId, currentUserId);
            map.put("iBlockU", iBlockU);
            map.put("uBlockI", uBlockI);
            if (iBlockU || uBlockI) {
                map.put("iFollowU", false);
                map.put("uFollowI", false);
            } else {
                // 互相都没有拉黑
                boolean iFollowU = userFollowService.checkIsFollowed(currentUserId, targetUserId);
                boolean uFollowI = userFollowService.checkIsFollowed(targetUserId, currentUserId);
                map.put("iFollowU", iFollowU);
                map.put("uFollowI", uFollowI);
            }
            return map;
        }, asyncPool);

        // 2. 启动公共任务 (onlyPublic = true)
        CompletableFuture<BaseProfileVO> baseCf = CompletableFuture.supplyAsync(
                () -> buildBaseProfile(targetUserId, userProfileDTO.getPageNum(), userProfileDTO.getPageSize(), true),
                asyncPool);

        try {
            CompletableFuture.allOf(socialCf, baseCf).join();
        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CustomException customException) {
                // 将业务异常剥离出来抛出，以便全局异常处理器捕获并返回给前端
                throw customException;
            }
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR);
        }

        // 4. 最终组装
        UserProfileVO vo = new UserProfileVO();
        // 使用 Spring 的 BeanUtils 将基础类的 13 个属性瞬间拷贝过来
        BeanUtils.copyProperties(baseCf.join(), vo);

        // 注入特有属性
        Map<String, Boolean> socialMap = socialCf.join();
        vo.setIFollowU(socialMap.get("iFollowU"));
        vo.setUFollowI(socialMap.get("uFollowI"));
        vo.setIBlockU(socialMap.get("iBlockU"));
        vo.setUBlockI(socialMap.get("uBlockI"));
        return vo;
    }

    @Override
    public MyProfileVO myProfile(MyProfileDTO myProfileDTO) {
        Long currentUserId = SecurityUtils.getCurrentUserId();

        // 1. 启动差异化任务：查私密的文章 从数据库Article表直接查询
        CompletableFuture<Long> privateCount = CompletableFuture.supplyAsync(() -> {
            LambdaQueryWrapper<Article> articleLambdaQueryWrapper = new LambdaQueryWrapper<>();
            // 私密
            articleLambdaQueryWrapper.eq(Article::getIsPublic, 0);
            // 作者是当前用户
            articleLambdaQueryWrapper.eq(Article::getAuthorId, currentUserId);
            // 状态是1：已经发布
            articleLambdaQueryWrapper.eq(Article::getStatus, 1);
            return articleMapper.selectCount(articleLambdaQueryWrapper);
        }, asyncPool);

        CompletableFuture<Long> draftCount = CompletableFuture.supplyAsync(() -> {
            LambdaQueryWrapper<Article> articleLambdaQueryWrapper = new LambdaQueryWrapper<>();
            // 私密（草稿箱还没发出去呢 肯定是私密） 这个条件其实加不加都行
            articleLambdaQueryWrapper.eq(Article::getIsPublic, 0);
            // 作者是当前用户
            articleLambdaQueryWrapper.eq(Article::getAuthorId, currentUserId);
            // 状态是0: 草稿
            articleLambdaQueryWrapper.eq(Article::getStatus, 0);
            return articleMapper.selectCount(articleLambdaQueryWrapper);
        }, asyncPool);

        // 2. 启动公共任务 (onlyPublic = false, 自己能看私密的)
        CompletableFuture<BaseProfileVO> baseCf = CompletableFuture.supplyAsync(
                () -> buildBaseProfile(currentUserId, myProfileDTO.getPageNum(), myProfileDTO.getPageSize(), false),
                asyncPool);

        try {
            CompletableFuture.allOf(privateCount, draftCount, baseCf).join();
        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CustomException customException) {
                // 将业务异常剥离出来抛出，以便全局异常处理器捕获并返回给前端
                throw customException;
            }
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR);
        }

        // 4. 最终组装
        MyProfileVO vo = new MyProfileVO();
        BeanUtils.copyProperties(baseCf.join(), vo);
        vo.setPrivateArticleCount(privateCount.join());
        vo.setDraftArticleCount(draftCount.join());
        return vo;
    }
}
