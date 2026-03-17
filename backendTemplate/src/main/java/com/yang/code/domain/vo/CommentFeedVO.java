package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CommentFeedVO {
    /**
     * 这条评论的id
     */
    private Long id;

    /**
     * 评论的帖子的id
     */
    private Long articleId;
    /**
     * 这条评论的作者的id
     */
    private Long userId;

    /**
     * 这条评论的根评论 ID，0 表示自身为一级评论
     */
    private Long rootId;

    /**
     * 父评论 ID，0 表示无
     */
    private Long parentId;

    /**
     * 被回复者用户 ID，0 表示无
     * 不是0 则代表这个评论是评论帖子的  而不是一条回复
     */
    private Long replyToUserId;

    /**
     * 评论的内容
     */
    private String content;
    /**
     * 评论的发布时间
     */
    private LocalDateTime createTime;

    /**
     * 评论的点赞数
     */
    private Integer likeCount;
    /**
     * 评论的热度分
     */
    private Double hotScore;

    /**
     * 评论的作者的名字
     */
    private String authorName;
    /**
     * 评论的作者的头像
     */
    private String authorAvatar;
    /**
     * 当前登录用户对于这条评论是否喜欢了
     */
    private boolean isLiked;
    /**
     * 这条评论的回复数
     */
    private Integer responseCount;
}
