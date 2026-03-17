package com.yang.code.domain.dto;


import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CommentCursorSearchDTO {

    /**
     * 文章ID 不能为null
     */
    @NotNull(message = "文章ID不能为空")
    private Long articleId;

    /**
     * 热度分游标（第一次请求的时候传null）
     * 后续每次把上一批返回回去的评论中，最小的score的值 作为下一次请求的cursorScore
     * 如果用户选择了最新这种方式查看评论区 那就是这个字段每次都传null即可
     */
    private Double cursorScore;

    /**
     * 评论的发布时间游标，用于分数相同时的决胜条件（第一次请求的时候传null）
     * 后续每次把上一批返回回去的数据中，创建时间最晚的作为下一次请求的 cursorCreateTime 传回后端
     */
    private LocalDateTime cursorCreateTime;

    /**
     * 每页展示数量，默认是 10
     */
    @NotNull(message = "每页展示数量不能为空")
    private Integer size = 10;


    /**
     * 排序方式：
     * 0 - 混合游标（默认）
     * 1 - 按最新排序（时间倒序）
     */
    @NotNull
    @Min(value = 0)
    @Max(value = 1)
    private Integer sortType = 0;
}
