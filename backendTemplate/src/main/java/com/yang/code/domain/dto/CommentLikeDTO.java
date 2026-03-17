package com.yang.code.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;


@Data
public class CommentLikeDTO {

    @NotNull(message = "评论id不能为空")
    private Long commentId;

    /**
     * 1=点赞  0=取消点赞
     */
    @NotNull(message = "操作类型不能为空")
    @Min(value = 0, message = "action 只能是 0 或 1")
    @Max(value = 1, message = "action 只能是 0 或 1")
    private Integer action;
}
