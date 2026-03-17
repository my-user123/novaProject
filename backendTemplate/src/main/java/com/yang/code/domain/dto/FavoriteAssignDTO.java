package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FavoriteAssignDTO {

    @NotNull(message = "文章ID不能为空")
    private Long articleId;

    @NotNull(message = "收藏夹ID不能为空")
    private Long folderId;
}