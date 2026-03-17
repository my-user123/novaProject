package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 消息已读回执请求参数。
 */
@Data
public class MessageReadAckDTO {

    /**
     * 会话ID。
     */
    @NotNull(message = "会话ID不能为空")
    private Long conversationId;

    /**
     * 已读到的消息ID。
     */
    @NotNull(message = "消息ID不能为空")
    private Long messageId;
}
