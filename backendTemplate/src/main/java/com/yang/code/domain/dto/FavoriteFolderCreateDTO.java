package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FavoriteFolderCreateDTO {

    @NotBlank(message = "收藏夹名称不能为空")
    private String name;

    private String description;

    @NotNull(message = "收藏夹可见性不能为空")
    private Integer isPublic = 0;
}