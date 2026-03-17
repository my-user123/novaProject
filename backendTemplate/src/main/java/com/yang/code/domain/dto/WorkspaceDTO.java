package com.yang.code.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 用户创建一个专栏的时候，向后端发送的DTO
 */
@Data
public class WorkspaceDTO {
    /**
     * 专栏名称
     */
    @NotBlank
    private String name;

    /**
     * 专栏简介
     */
    private String description;

    /**
     * 封面图URL
     */
    private String coverUrl;

    /**
     * 是否公开: 0-私密, 1-公开
     */
    @NotNull()
    @Min(value = 0)
    @Max(value = 1)
    private Integer isPublic = 1;
}
