package com.yang.code.domain.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SubCommentQueryDTO {

    @NotNull(message = "根评论ID不能为空")
    private Long rootId;

    @Min(value = 1, message = "页码不能小于1")
    private Integer current = 1;

    @Min(value = 1, message = "每页条数不能小于1")
    private Integer size = 10;
}