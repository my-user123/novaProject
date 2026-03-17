package com.yang.code.domain.vo;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文章详情展示数据（包含大文本正文）
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ArticleDetailVO {
    /**
     * 文章id
     */
    private Long id;
    /**
     * 作者ID
     */
    private Long authorId;

    /**
     * 作者昵称
     */
    private String authorName;

    /**
     * 作者头像 URL
     */
    private String authorAvatar;

    /**
     * 分类ID
     */
    private Long categoryId;

    /**
     * 分类名称（方便详情页展示标签）
     */
    private String categoryName;

    /**
     * 文章的封面图
     */
    private String coverUrl;

    /**
     * 文章标题
     */
    private String title;

    /**
     * 文章摘要
     */
    private String summary;

    /**
     * 文章正文内容（富文本 HTML 或 Markdown）
     */
    private String content;

    /**
     * 文章发布时间
     */
    private LocalDateTime createTime;

    /**
     * 预估阅读所需要的时间
     */
    private Integer readTime;

    /**
     * 文章的标签
     */
    private List<String> tags;


    /**
     * 当前登录用户是否已点赞（用于前端点亮小红心）
     */
    private Boolean isLiked;

    /**
     * 当前登录用户是否已收藏
     */
    private Boolean isCollected;

    /**
     * 当前登录用户是否已关注该作者
     */
    private Boolean isFollowed;


    // 帖子的数据情况
    /**
     * 点赞数
     */
    private Long likeCount;

    /**
     * 收藏数
     */
    private Long collectCount;

    /**
     * 评论数
     */
    private Long commentCount;

    /**
     * 浏览量
     */
    private Long viewCount;

}