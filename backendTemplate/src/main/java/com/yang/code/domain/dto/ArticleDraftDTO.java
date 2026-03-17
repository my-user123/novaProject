package com.yang.code.domain.dto;

import lombok.Data;

/**
 * 存草稿的请求参数（所有字段均可选）
 */
@Data
public class ArticleDraftDTO {

    /**
     * 文章标题（可选）
     */
    private String title;
    /**
     * 文章摘要（可选）
     */
    private String summary;
    /**
     * 文章正文（可选）
     */
    private String content;
    /**
     * 分类ID（可选）
     */
    private Long categoryId;

    /**
     * 预估阅读时间（分钟，可选）
     */
    private Integer readTime;
    
    /**
     * 封面图URL（可选）
     */
    private String coverUrl;
}
