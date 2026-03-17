package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息已读用户信息。
 */
@Data
public class MessageReadUserVO {

    /**
     * 用户ID。
     */
    private Long userId;

    /**
     * 已读时间。
     */
    private LocalDateTime readTime;
}
