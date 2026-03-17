package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.ArticleLikeDTO;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.entity.ArticleLike;
import com.yang.code.mapper.ArticleLikeMapper;
import com.yang.code.mapper.ArticleMapper;
import com.yang.code.mq.producer.LikeProducer;
import com.yang.code.service.ArticleLikeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import static com.yang.code.common.constant.RedisKeyConstants.*;

/**
 * 文章点赞服务实现类
 *
 * @author yang
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleLikeServiceImpl extends ServiceImpl<ArticleLikeMapper, ArticleLike>
        implements ArticleLikeService {

    private final ArticleMapper articleMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final LikeProducer likeProducer;


    // 这里我们直接从数据库中进行查询
    @Override
    public boolean isLiked(Long articleId, Long userId) {
        LambdaQueryWrapper<ArticleLike> articleLikeLambdaQueryWrapper = new LambdaQueryWrapper<>();
        articleLikeLambdaQueryWrapper.eq(ArticleLike::getUserId, userId);
        articleLikeLambdaQueryWrapper.eq(ArticleLike::getArticleId, articleId);
        ArticleLike one = this.getOne(articleLikeLambdaQueryWrapper);
        return one != null;
    }

    /**
     * @param dto 前端传递的参数 包括：操作的文章id 和 对应的操作类型
     */
    @Override
    public boolean toggleLike(ArticleLikeDTO dto) {
        Long articleId = dto.getArticleId();
        // 1=点赞 0=取消点赞
        Integer action = dto.getAction();
        Long currentUserId = SecurityUtils.getCurrentUserId();
        Article article = articleMapper.selectById(articleId);
        if (article == null) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(),
                    "文章走丢了，暂时无法操作");
        }
        Long authorId = article.getAuthorId();
        int delta = (action == 1) ? 1 : -1;
        boolean isLiked = isLiked(articleId, currentUserId);

        // ===== 核心变为 Redis 操作 =====
        if (action == 1) {
            if (isLiked) {
                // 已经点赞了 返回的是操作后的状态
                return true;
            }
        } else {
            // action==0 想要取消点赞
            if (!isLiked) {
                return false;
            }
        }
        // 更新 帖子 和 用户的数据（增量 Hash 与 Dirty Set）
        updateLikeStatsInRedis(articleId, authorId, delta);
        // 使用串行流水线模式
        likeProducer.sendLikeEvent(currentUserId, authorId, articleId, action);
        return action == 1;
    }

    /**
     * 更新点赞相关的 Redis 统计数据
     * 使用 Pipeline 将 6 次 Redis IO 合并成 1 次网络请求
     * pipeline 不能用返回值决定是否执行增量
     * 中途某条命令失败，其他命令照常执行
     * （需要原子性用 Lua 脚本）
     *
     * @param articleId 文章 id
     * @param authorId  作者 id
     * @param delta     +1 表示点赞 -1 表示取消点赞
     */
    private void updateLikeStatsInRedis(Long articleId, Long authorId, int delta) {

        // 提前判断两个展示缓存 key 是否存在
        // 放在 Pipeline 外面，因为 Pipeline 不支持中途读取结果
        boolean postStatsExists = Boolean.TRUE.equals(
                redisTemplate.hasKey(RedisKeyConstants.postStats(articleId)));
        boolean userStatsExists = Boolean.TRUE.equals(
                redisTemplate.hasKey(RedisKeyConstants.userStats(authorId)));

        // Pipeline：把所有写操作打包成一批，一次网络请求全部发出去
        // 注意：Pipeline 里的命令是异步发送的，不能在里面读取返回值
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            @SuppressWarnings("unchecked")
            public Object execute(RedisOperations operations) {
                // ===== 帖子统计三件套 =====
                // 脏数据桶标记
                operations.opsForSet().add(POST_DIRTY_SET, String.valueOf(articleId));
                // 增量桶
                operations.opsForHash().increment(postDelta(articleId), "like_count", delta);
                // 展示缓存（只有存在才更新）
                if (postStatsExists) {
                    operations.opsForHash().increment(postStats(articleId), "like_count", delta);
                }

                // ===== 作者统计三件套 =====
                // 脏数据桶标记
                operations.opsForSet().add(USER_DIRTY_SET, String.valueOf(authorId));
                // 增量桶
                operations.opsForHash().increment(userDelta(authorId), "like_received_count", delta);
                // 展示缓存（只有存在才更新）
                if (userStatsExists) {
                    operations.opsForHash().increment(userStats(authorId), "like_received_count", delta);
                }

                return null; // Pipeline 固定返回 null
            }
        });
    }

}
