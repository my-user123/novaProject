package com.yang.code.domain.dto;


import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 获取文章详细内容请求参数
 */
@Data
public class ArticleDetailDTO {

    /**
     * 文章ID (必传)
     */
    @NotNull(message = "请传入具体的帖子的id")
    private Long articleId;
}
