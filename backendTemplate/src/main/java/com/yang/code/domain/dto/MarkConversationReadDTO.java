package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MarkConversationReadDTO {

    /**
     * 会话ID。
     */
    @NotNull(message = "会话ID不能为空")
    private Long conversationId;

    /**
     * 最后一条已读消息ID。
     */
    @NotNull(message = "最后已读消息ID不能为空")
    private Long lastReadMessageId;
}
