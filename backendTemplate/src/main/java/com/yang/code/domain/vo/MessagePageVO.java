package com.yang.code.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 会话消息分页返回对象。
 */
@Data
public class MessagePageVO {

    /**
     * 当前页消息列表（按时间正序返回，便于前端直接渲染）。
     */
    private List<MessageVO> records;

    /**
     * 下一页游标（用于继续查询更早消息）。
     */
    private Long nextCursor;

    /**
     * 是否还有下一页。
     */
    private Boolean hasMore;
}
