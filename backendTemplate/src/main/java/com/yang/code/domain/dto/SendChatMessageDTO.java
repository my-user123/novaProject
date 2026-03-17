package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发送聊天消息请求参数。
 */
@Data
public class SendChatMessageDTO {

    /**
     * 会话ID。
     * <p>
     * 已存在会话时传该字段；首条单聊消息前端传null
     * </p>
     */
    private Long conversationId;

    /**
     * 单聊目标用户ID。
     * <p>
     * 仅当 conversationId 为null时生效，用于查找/创建单聊会话。
     * conversationId 前端传的不是null的时候，代表已经有会话了 这个字段传null
     * </p>
     */
    private Long targetUserId;

    /**
     * 消息类型：text/image/file/system。
     */
    @NotBlank(message = "消息类型不能为空")
    private String messageType;

    /**
     * 消息内容（文本或JSON字符串）。
     */
    @NotBlank(message = "消息内容不能为空")
    @Size(max = 4000, message = "消息内容过长")
    private String content;

    /**
     * 客户端消息ID（幂等防重、回执对齐）。
     */
    @NotBlank(message = "客户端消息ID不能为空")
    private String clientMsgId;
}