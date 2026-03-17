package com.yang.code.domain.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 私聊/群聊消息的 WebSocket 推送载荷。
 */
@Data
@Builder
public class WsChatMessagePayload {

    /**
     * 消息ID。
     */
    private Long id;

    /**
     * 会话ID。
     */
    private Long conversationId;

    /**
     * 发送者ID。
     */
    private Long senderId;

    /**
     * 消息类型（text/image/file/system）。
     */
    private String messageType;

    /**
     * 消息内容。
     */
    private String content;

    /**
     * 客户端消息幂等ID。
     */
    private String clientMsgId;

    /**
     * 发送时间。
     */
    private LocalDateTime sendTime;

    /**
     * 消息状态（0-normal，1-recalled，2-deleted）。
     */
    private Integer status;
}
