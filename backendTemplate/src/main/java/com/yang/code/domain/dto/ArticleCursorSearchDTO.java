package com.yang.code.domain.dto;

import lombok.Data;

/**
 * 文章游标分页搜索请求参数
 */
@Data
public class ArticleCursorSearchDTO {

    /**
     * 用户输入搜索的关键词，为 null 则不搜索关键词
     */
    private String searchText;

    /**
     * 用户选择的分类，为 null 则代表全部
     */
    private Integer categoryId;

    /**
     * 热度分游标（第一页/下拉刷新时传 null）
     * 后续每次传入上一批返回给前端的数据中热度分最低的那个值，来获取下一批数据
     */
    private Double cursorScore;

    /**
     * ID游标，用于分数相同时的决胜条件（第一页/下拉刷新时传 null）
     * 后续每次传入上一批返回给前端的数据中 ID 最大的那个值，来获取下一批数据
     */
    private Long cursorId;

    /**
     * 每页展示数量，默认是 10
     */
    private Integer size = 20;
}