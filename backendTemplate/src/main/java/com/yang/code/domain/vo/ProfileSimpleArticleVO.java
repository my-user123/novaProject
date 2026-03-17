package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProfileSimpleArticleVO {
    /**
     * 文章ID
     */
    private Long id;

    /**
     * 文章标题
     */
    private String title;

    /**
     * 文章封面图 URL
     */
    private String coverUrl;

    /**
     * 文章的总结/摘要
     */
    private String summary;

    /**
     * 文章的作者的ID
     */
    private Long authorId;

    /**
     * 这篇帖子的发布/创作时间
     */
    private LocalDateTime createTime;

    /**
     * 帖子的预估阅读所需要的时间
     */
    private Integer readTime;

    /**
     * 是否置顶：0-否，1-是；每位用户最多 3 篇置顶
     */
    private Integer isTop;

    /**
     * 帖子所属的分类id
     */
    private Long categoryId;

    /**
     * 所属专栏ID（null 表示未归属专栏）。
     */
    private Long workspaceId;

    /**
     * 帖子所属的分类名
     */
    private String categoryName;

    // 帖子的数据情况
    /**
     * 这篇文章的点赞数
     */
    private Long likeCount;

    /**
     * 这篇文章的浏览量
     */
    private Long viewCount;

    /**
     * 收藏量
     */
    private Long collectCount;
    /**
     * 评论量
     */
    private Long commentCount;


}
