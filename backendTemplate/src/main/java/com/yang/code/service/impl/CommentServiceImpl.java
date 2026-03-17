package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.CommentCursorSearchDTO;
import com.yang.code.domain.dto.CommentLikeDTO;
import com.yang.code.domain.dto.CommentPublishDTO;
import com.yang.code.domain.dto.SubCommentQueryDTO;
import com.yang.code.domain.entity.Comment;
import com.yang.code.domain.entity.CommentLike;
import com.yang.code.domain.entity.CommentStat;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.vo.CommentCursorPageVO;
import com.yang.code.domain.vo.CommentFeedVO;
import com.yang.code.domain.vo.SubCommentVO;
import com.yang.code.mapper.CommentLikeMapper;
import com.yang.code.mapper.CommentMapper;
import com.yang.code.mapper.CommentStatMapper;
import com.yang.code.mq.producer.CommentLikeProducer;
import com.yang.code.mq.producer.CommentNotifyProducer;
import com.yang.code.service.CommentService;
import com.yang.code.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 评论服务实现类
 *
 * @author yang
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommentServiceImpl extends
        ServiceImpl<CommentMapper, Comment> implements CommentService {

    private final CommentMapper commentMapper;
    private final CommentStatMapper commentStatMapper;
    private final CommentLikeMapper commentLikeMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final UserService userService;
    private final CommentLikeProducer commentLikeProducer;
    private final CommentNotifyProducer commentNotifyProducer;

    @Override
    public CommentCursorPageVO searchComment(CommentCursorSearchDTO dto) {
        if (dto.getSortType() != null && dto.getSortType() == 0) {
            // 默认
            return this.defaultSearch(dto);
        } else {
            return this.latestSearch(dto);
        }
    }


    /**
     * 用户点赞/取消点赞某条评论
     *
     * @param currentUserId  当前登录用户id
     * @param commentLikeDTO 包括：commentId 和 action
     */
    @Override
    public boolean toggleLike(Long currentUserId, CommentLikeDTO commentLikeDTO) {
        Long commentId = commentLikeDTO.getCommentId();
        // 1=点赞 0=取消点赞
        Integer action = commentLikeDTO.getAction();

        // 评论不存在时，直接拒绝，避免写入无效增量。
        if (this.getById(commentId) == null) {
            throw new CustomException("评论不存在或已删除");
        }

        // 改为查 DB 判断当前点赞状态，不依赖 Redis 命中。
        boolean member = commentLikeMapper.selectOne(new LambdaQueryWrapper<CommentLike>()
                .eq(CommentLike::getUserId, currentUserId)
                .eq(CommentLike::getCommentId, commentId)) != null;
        if (member && action == 1)
            return true;
        if (!member && action == 0)
            return false;

        // 评论点赞关系改为 MQ 异步落库（消费者端做幂等去重）。
        commentLikeProducer.sendCommentLikeEvent(currentUserId, commentId, action);

        // 影响的数据：
        // 1.comment_like 关系表（已实时落库）
        // 2.comment_stats 增量（通过 Redis + 定时任务同步）
        int delta = (action == 1) ? 1 : -1;
        // 不管是点赞了 还是取消了 这个评论都变脏了
        redisTemplate.opsForSet().add(RedisKeyConstants.COMMENT_DIRTY_SET, String.valueOf(commentId));
        redisTemplate.opsForHash().increment(RedisKeyConstants.commentDelta(commentId), "like_count", delta);
        // 评论的数据--两个:点赞数和回复数  先看一下就是redis常量文件里面的key是否存在
        return action == 1;
    }

    /**
     * 评论视频 或者 回复评论
     *
     * @param currentUserId     当前用户id
     * @param commentPublishDTO 前端传递的内容
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CommentFeedVO publishComment(Long currentUserId, CommentPublishDTO commentPublishDTO) {
        Long articleId = commentPublishDTO.getArticleId();
        Long replyCommentId = commentPublishDTO.getReplyCommentId();
        String content = commentPublishDTO.getContent();

        PublishParams publishParams = validateAndNormalizePublishParams(articleId, commentPublishDTO);
        Long rootCommentId = publishParams.rootCommentId();
        Long targetUserId = publishParams.targetUserId();

        /**
         * 1.帖子的评论数+1 脏数据添加 第三个存在的话就修改 redis的操作 放在mysql操作的后面执行
         * 2.评论表 新增这条记录 mysql
         * 3.如果是回复别人的评论 那么被回复的那条评论a，回复数+1 redis 脏数据桶+增量变化  还有就是 这条评论的root属于的rooter评论的回复数+1
         */
        Comment comment = new Comment();
        comment.setArticleId(articleId);
        comment.setUserId(currentUserId);
        comment.setRootId(rootCommentId);
        comment.setParentId(replyCommentId != null ? replyCommentId : 0);
        comment.setReplyToUserId(targetUserId);
        comment.setContent(content);
        this.save(comment);
        // 回显:刚插入的评论的id
        Long commentId = comment.getId();
        CommentStat commentStat = new CommentStat();
        commentStat.setCommentId(commentId);
        commentStat.setLikeCount(0);
        commentStat.setResponseCount(0);
        commentStat.setHotScore(BigDecimal.ZERO);
        commentStatMapper.insert(commentStat);
        // 这篇文章的三件套
        redisTemplate.opsForSet().add(RedisKeyConstants.POST_DIRTY_SET, String.valueOf(articleId));
        redisTemplate.opsForHash().increment(RedisKeyConstants.postDelta(articleId),
                "comment_count", 1);
        // postStats 仅在展示缓存存在时才做增量更新，避免无意义回填。
        if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.postStats(articleId)))) {
            redisTemplate.opsForHash().increment(RedisKeyConstants.postStats(articleId),
                    "comment_count", 1);
        }

        // 如果是回复别人的评论 不是评论文章的话：那么这个被回复的评论就脏了
        if (replyCommentId != null) {
            redisTemplate.opsForSet().add(RedisKeyConstants.COMMENT_DIRTY_SET, String.valueOf(replyCommentId));
            redisTemplate.opsForHash().increment(RedisKeyConstants.commentDelta(replyCommentId), "response_count", 1);

            // 根评论肯定也脏了
            if (!replyCommentId.equals(rootCommentId)) {
                redisTemplate.opsForSet().add(RedisKeyConstants.COMMENT_DIRTY_SET, String.valueOf(rootCommentId));
                redisTemplate.opsForHash().increment(RedisKeyConstants.commentDelta(rootCommentId), "response_count",
                        1);
            }
        }

        commentNotifyProducer.sendCommentNotifyEvent(
            currentUserId,
            articleId,
            replyCommentId,
            targetUserId,
            comment.getCreateTime()
        );

        // 组装返回给前端的 CommentFeedVO
        User author = userService.ensureUserInfoInRedis(currentUserId)
                .orElseThrow(() -> new CustomException("获取当前用户信息失败"));

        CommentFeedVO vo = new CommentFeedVO();
        vo.setId(commentId);
        vo.setArticleId(articleId);
        vo.setContent(content);
        vo.setResponseCount(0);
        vo.setLikeCount(0);
        vo.setHotScore(0.0);
        vo.setCreateTime(comment.getCreateTime() == null ? LocalDateTime.now() : comment.getCreateTime());
        vo.setUserId(currentUserId);
        vo.setRootId(comment.getRootId());
        vo.setParentId(comment.getParentId());
        vo.setReplyToUserId(comment.getReplyToUserId());
        vo.setAuthorName(author.getUsername());
        vo.setAuthorAvatar(author.getAvatar());
        vo.setLiked(false);
        return vo;
    }

    /**
     * 校验并规范化发表评论参数，防止绕过前端构造脏回复关系。
     */
    private PublishParams validateAndNormalizePublishParams(Long articleId, CommentPublishDTO dto) {
        Long rootCommentId = dto.getRootCommentId();
        Long replyCommentId = dto.getReplyCommentId();
        Long targetUserId = dto.getTargetUserId();

        if (replyCommentId == null) {
            // 一级评论：root/reply/target 都应为空。
            if (rootCommentId != null || targetUserId != null) {
                throw new CustomException("一级评论参数不合法");
            }
            return new PublishParams(0L, 0L);
        }

        // 必须能找到被回复的评论，且属于同一篇文章。
        Comment parentComment = this.getById(replyCommentId);
        if (parentComment == null) {
            throw new CustomException("被回复评论不存在或已删除");
        }
        if (!Objects.equals(parentComment.getArticleId(), articleId)) {
            throw new CustomException("回复关系与文章不匹配");
        }

        // 根评论以 parentComment 反推，防止前端伪造 rootCommentId。
        Long expectedRootId = parentComment.getRootId() == 0
                ? parentComment.getId()
                : parentComment.getRootId();
        if (rootCommentId != null && !Objects.equals(rootCommentId, expectedRootId)) {
            throw new CustomException("根评论参数不合法");
        }

        // 确认根评论存在且确实是一级评论。
        Comment rootComment = this.getById(expectedRootId);
        if (rootComment == null || rootComment.getRootId() != 0
                || !Objects.equals(rootComment.getArticleId(), articleId)) {
            throw new CustomException("根评论不存在或不合法");
        }

        // 被回复用户应与 parentComment 作者一致，避免 targetUserId 伪造。
        Long expectedTargetUserId = parentComment.getUserId();
        if (targetUserId != null && !Objects.equals(targetUserId, expectedTargetUserId)) {
            throw new CustomException("目标用户参数不合法");
        }
        return new PublishParams(expectedRootId, expectedTargetUserId);
    }

    @Override
    public Page<SubCommentVO> getSubComments(SubCommentQueryDTO dto) {
        Page<SubCommentVO> page = new Page<>(dto.getCurrent(), dto.getSize());
        Page<SubCommentVO> resultPage = commentMapper.searchSubComments(page, dto.getRootId());
        fillSubCommentLikeStatus(resultPage.getRecords());
        return resultPage;
    }

    /**
     * 删除一条评论
     *
     * @param currentUserId 当前登录的用户id
     * @param commentId     用户想要删除的评论id
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long currentUserId, Long commentId) {
        Comment comment = this.getById(commentId);
        if (comment == null) {
            throw new CustomException("该评论不存在或已被删除");
        }
        Long articleId = comment.getArticleId();
        Long userId = comment.getUserId();
        Long rootId = comment.getRootId();
        if (!Objects.equals(userId, currentUserId)) {
            throw new CustomException("无法删除他人的评论");
        }
        // 1.comment 表 删除 逻辑删除
        this.removeById(commentId);
        // 3. 检查这个评论 是否有子评论 如果有的话 则这些子评论也要全部逻辑删除 where root_id=commentId
        LambdaQueryWrapper<CommentStat> wrapper = new LambdaQueryWrapper<CommentStat>().eq(CommentStat::getCommentId,
                commentId);
        CommentStat commentStat = commentStatMapper.selectOne(wrapper);
        if (commentStat == null) {
            throw new CustomException("服务器异常，请稍后重试");
        }
        Integer responseCount = commentStat.getResponseCount();
        List<Long> commentIds = new ArrayList<>();
        if (responseCount > 0) {
            LambdaQueryWrapper<Comment> eq = new LambdaQueryWrapper<Comment>().eq(Comment::getRootId, commentId);
            commentIds = new ArrayList<>(this.list(eq).stream().map(Comment::getId).toList());
            this.remove(eq);
        }
        // 2.comment_stats表 逻辑删除
        commentIds.add(commentId);
        commentStatMapper.delete(new LambdaQueryWrapper<CommentStat>().in(CommentStat::getCommentId, commentIds));
        int number = commentIds.size();
        if (rootId != 0) {
            // 代表这个评论不是根评论 那么就得删除这个根评论的回复数
            redisTemplate.opsForSet().add(RedisKeyConstants.COMMENT_DIRTY_SET, String.valueOf(rootId));
            redisTemplate.opsForHash().increment(RedisKeyConstants.commentDelta(rootId),
                    "response_count", -number);

        }
        // 4. redis中 comment的两个数据结构 清除一下 防止同步的时候出现意外
        // 这里可以换成pipeline
        for (Long id : commentIds) {
            redisTemplate.opsForSet().remove(RedisKeyConstants.COMMENT_DIRTY_SET, id);
            // 如果这个key存在的话 那就删除 不在的话 正合我意
            redisTemplate.delete(RedisKeyConstants.commentDelta(id));
        }

        // 5. 对应的文章表的redis的字段 脏了 且减去很多
        redisTemplate.opsForSet().add(RedisKeyConstants.POST_DIRTY_SET, String.valueOf(articleId));
        redisTemplate.opsForHash().increment(RedisKeyConstants.postDelta(articleId),
                "comment_count", -number);
        // postStats 仅在展示缓存存在时才做增量更新，避免无意义回填。
        if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.postStats(articleId)))) {
            redisTemplate.opsForHash().increment(RedisKeyConstants.postStats(articleId),
                    "comment_count", -number);
        }

    }

//    private CommentCursorPageVO defaultSearch(CommentCursorSearchDTO commentCursorSearchDTO) {
//        Long articleId = commentCursorSearchDTO.getArticleId();
//        Double cursorScore = commentCursorSearchDTO.getCursorScore();
//        LocalDateTime cursorCreateTime = commentCursorSearchDTO.getCursorCreateTime();
//        Integer size = commentCursorSearchDTO.getSize();
//
//        // 1. 检查防穿透 Key，绑定文章 ID
//        String noCommentKey = "no_comment_yet:" + articleId;
//        if (Boolean.TRUE.equals(redisTemplate.hasKey(noCommentKey))) {
//            return new CommentCursorPageVO();
//        }
//        // 构建key
//        String redisKey = String.format(
//                ARTICLE_COMMENT_INFO + "articleId_%d:score_%s:createTime_%s:size_%d",
//                articleId,
//                cursorScore == null ? "0" : cursorScore,
//                cursorCreateTime == null ? "0" : cursorCreateTime,
//                size);
//        CommentCursorPageVO result;
//        // 2. 尝试查缓存
//        if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
//            // 命中缓存，直接拿公共数据
//            result = (CommentCursorPageVO) redisTemplate.opsForValue().get(redisKey);
//        } else {
//            // 3. 未命中：三表连表查询 (size + 1 哨兵)
//            List<CommentFeedVO> commentFeedVOList = new ArrayList<>(
//                    commentMapper.searchComment(articleId,
//                            cursorScore,
//                            cursorCreateTime,
//                            // size+1 作为哨兵
//                            size + 1));
//            // 短路机制
//            if (commentFeedVOList.isEmpty()) {
//                // 直接返回空
//                // 防止缓存击穿：redis 中加入 特殊的标记 设置较短的过期时间
//                redisTemplate.opsForValue().set(noCommentKey, 1, 60, TimeUnit.SECONDS);
//                return new CommentCursorPageVO();
//            }
//            // 组装返回结果 (此时先不要填入个人点赞状态)
//            Boolean hasMore = commentFeedVOList.size() > size;
//            if (hasMore) {
//                commentFeedVOList.remove(commentFeedVOList.size() - 1);
//            }
//
//            result = new CommentCursorPageVO();
//            result.setList(commentFeedVOList);
//            result.setNextCursorScore(
//                    hasMore ? commentFeedVOList.get(commentFeedVOList.size() - 1).getHotScore() : null);
//            result.setNextCursorCreateTime(
//                    hasMore ? commentFeedVOList.get(commentFeedVOList.size() - 1).getCreateTime() : null);
//            result.setHasMore(hasMore);
//            // 将【纯净版】的数据放入 Redis，公共缓存不沾染个人状态
//            // todo : 导致评论区有两分钟的延迟 只能说这里见仁见智
//            redisTemplate.opsForValue().set
//                    (redisKey, result, 2, TimeUnit.MINUTES);
//        }
//        // 4. 无论走缓存还是 DB，最后一步统一填充当前用户的点赞状态
//        // 这里是引用传递
//        fillUserLikeStatus(result.getList());
//        return result;
//    }


    private CommentCursorPageVO defaultSearch(CommentCursorSearchDTO commentCursorSearchDTO) {
        Long articleId = commentCursorSearchDTO.getArticleId();
        Double cursorScore = commentCursorSearchDTO.getCursorScore();
        LocalDateTime cursorCreateTime = commentCursorSearchDTO.getCursorCreateTime();
        Integer size = commentCursorSearchDTO.getSize();
        // 每次直接查数据库，size + 1 作为哨兵判断是否还有下一页
        List<CommentFeedVO> commentFeedVOList = new ArrayList<>(
                commentMapper.searchComment(
                        articleId,
                        cursorScore,
                        cursorCreateTime,
                        size + 1));

        if (commentFeedVOList.isEmpty()) {
            return new CommentCursorPageVO();
        }

        Boolean hasMore = commentFeedVOList.size() > size;
        if (hasMore) {
            commentFeedVOList.remove(commentFeedVOList.size() - 1);
        }
        CommentCursorPageVO result = new CommentCursorPageVO();
        result.setList(commentFeedVOList);
        result.setNextCursorScore(
                hasMore ? commentFeedVOList.get(commentFeedVOList.size() - 1).getHotScore() : null);
        result.setNextCursorCreateTime(
                hasMore ? commentFeedVOList.get(commentFeedVOList.size() - 1).getCreateTime() : null);
        result.setHasMore(hasMore);

        // 最后统一填充当前用户点赞状态
        fillUserLikeStatus(result.getList());
        return result;

    }


    /**
     * 用户选择查看最新的评论
     *
     * @param commentCursorSearchDTO 接收的参数
     * @return CommentCursorPageVO 返回给前端的数据
     */
    private CommentCursorPageVO latestSearch(CommentCursorSearchDTO commentCursorSearchDTO) {
        Long articleId = commentCursorSearchDTO.getArticleId();
        // 一定是null
        Double cursorScore = commentCursorSearchDTO.getCursorScore();
        // 第一次是null 后续不是
        LocalDateTime cursorCreateTime = commentCursorSearchDTO.getCursorCreateTime();
        Integer size = commentCursorSearchDTO.getSize();

        // 只能每次查询数据库 双表联查 + 排序(一张表排序)
        // 不写sql了 先查询comment表
        List<CommentFeedVO> commentFeedVOList = new ArrayList<>(
                commentMapper.searchLatest(articleId, cursorCreateTime,
                        // size+1 作为哨兵
                        size + 1));
        if (commentFeedVOList.isEmpty()) {
            return new CommentCursorPageVO();
        }
        // 设置是否喜欢字段
        fillUserLikeStatus(commentFeedVOList);
        // 组装返回的结果
        Boolean hasMore = commentFeedVOList.size() > size;
        if (hasMore) {
            commentFeedVOList.remove(commentFeedVOList.size() - 1);
        }
        CommentCursorPageVO result = new CommentCursorPageVO();
        result.setList(commentFeedVOList);
        result.setNextCursorScore(hasMore ? commentFeedVOList.get(commentFeedVOList.size() - 1).getHotScore() : null);
        result.setNextCursorCreateTime(
                hasMore ? commentFeedVOList.get(commentFeedVOList.size() - 1).getCreateTime() : null);
        result.setHasMore(hasMore);
        return result;
    }

    /**
     * 抽取出的独立方法：填充当前用户的点赞状态
     */
    private void fillUserLikeStatus(List<CommentFeedVO> list) {
        if (list == null || list.isEmpty())
            return;

        // 用户未登录，全设为 false
        if (!SecurityUtils.isAuthenticated()) {
            list.forEach(vo -> vo.setLiked(false));
            return; // 直接返回，不再往下走查库逻辑！
        }

        Long currentUserId = SecurityUtils.getCurrentUserId();
        List<Long> commentIdsList = list.stream().
                map(CommentFeedVO::getId).distinct().toList();

        List<CommentLike> userLikes = commentLikeMapper.selectList(
                new LambdaQueryWrapper<CommentLike>()
                        .eq(CommentLike::getUserId, currentUserId)
                        .in(CommentLike::getCommentId, commentIdsList));

        Set<Long> likedCommentIdSet = userLikes.stream()
                .map(CommentLike::getCommentId)
                .collect(Collectors.toSet());

        for (CommentFeedVO vo : list) {
            vo.setLiked(likedCommentIdSet.contains(vo.getId()));
        }
    }

    // 关于用户对于评论的状态 就是喜欢和没有喜欢 其实也可以就是维护两个redis数据结构
    // 一个是以用户为主的 一个是以评论为主的 然后通过MQ消息队列进行同步到数据库中
    // 但是这里美没有这么做 而是采取了查询数据库 心里知道就行
    private void fillSubCommentLikeStatus(List<SubCommentVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }

        if (!SecurityUtils.isAuthenticated()) {
            list.forEach(vo -> vo.setIsLiked(false));
            return;
        }

        Long currentUserId = SecurityUtils.getCurrentUserId();
        List<Long> commentIds = list.stream().map(SubCommentVO::getId).distinct().toList();
        if (commentIds.isEmpty()) {
            return;
        }

        List<CommentLike> userLikes = commentLikeMapper.selectList(
                new LambdaQueryWrapper<CommentLike>()
                        .eq(CommentLike::getUserId, currentUserId)
                        .in(CommentLike::getCommentId, commentIds));

        Set<Long> likedCommentIdSet = userLikes.stream()
                .map(CommentLike::getCommentId)
                .collect(Collectors.toSet());

        list.forEach(vo -> vo.setIsLiked(likedCommentIdSet.contains(vo.getId())));
    }

    private record PublishParams(Long rootCommentId, Long targetUserId) {
    }
}
