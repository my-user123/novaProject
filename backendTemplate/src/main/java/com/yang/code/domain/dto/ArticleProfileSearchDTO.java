package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 个人主页文章分页搜索请求参数
 */
@Data
public class ArticleProfileSearchDTO {

    /**
     * 指定的作者ID（必填）
     */
    @NotNull(message = "作者ID不能为空")
    private Long authorId;

    /**
     * ID游标，第一页时传 null，后续每次传入上一批数据中 ID 最小的那个值
     */
    private Long cursorId;

    /**
     * 每页展示数量，默认是 10
     */
    private Integer size = 10;
}
