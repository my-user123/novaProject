package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class CommentCursorPageVO {
    /**
     * 0.List<CommentFeedVO>
     * 1.hasMore
     * 2.下一次请求的热度分游标
     * 3.下一次请求的创建时间游标
     */

    /**
     * 当前页的文章摘要列表
     */
    private List<CommentFeedVO> list;

    /**
     * 下一次请求的热度分游标
     */
    private Double nextCursorScore;

    /**
     * 下一次请求的 创建时间 游标
     */
    private LocalDateTime nextCursorCreateTime;

    /**
     * 是否还有更多数据 (true: 还有, false: 到底了)
     */
    private Boolean hasMore;
}
