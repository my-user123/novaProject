package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通过信息流，展示的文章摘要数据（不包含大文本正文）
 */
@Data
public class ArticleFeedVO {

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
     * 作者昵称
     */
    private String authorName;

    /**
     * 作者头像 URL
     */
    private String authorAvatar;

    /**
     * 当前热度分（用于传递给下一次请求做游标）
     */
    private Double hotScore;

    /**
     * 这篇帖子的发布/创作时间
     */
    private LocalDateTime createTime;

    /**
     * 帖子的预估阅读所需要的时间
     */
    private Integer readTime;

    /**
     * 帖子所属的分类id
     */
    private Long categoryId;

    /**
     * 帖子所属的分类名
     */
    private String categoryName;

}