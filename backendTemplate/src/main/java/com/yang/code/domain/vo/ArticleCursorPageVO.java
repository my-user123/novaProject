package com.yang.code.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 游标分页返回结果统一封装
 */
@Data
public class ArticleCursorPageVO {

    /**
     * 当前页的文章摘要列表
     */
    private List<ArticleFeedVO> list;


    /**
     * 下一次请求的热度分游标
     */
    private Double nextCursorScore;

    /**
     * 下一次请求的 ID 游标
     */
    private Long nextCursorId;

    /**
     * 是否还有更多数据 (true: 还有, false: 到底了)
     */
    private Boolean hasMore;
}