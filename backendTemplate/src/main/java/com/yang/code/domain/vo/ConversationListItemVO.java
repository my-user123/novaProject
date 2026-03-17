package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConversationListItemVO {

    /**
     * 会话ID
     */
    private Long conversationId;

    /**
     * 会话类型：1-single，2-group
     */
    private Integer conversationType;

    /**
     * 列表展示标题（单聊通常为对端昵称，群聊为群名）
     */
    private String title;

    /**
     * 单聊对端用户ID（群聊可为空）
     */
    private Long targetUserId;

    /**
     * 单聊对端用户名
     */
    private String targetUsername;

    /**
     * 头像 单聊的话 一般设置成对方用户的头像
     * 群聊的话 展示的就是群聊的头像
     */
    private String avatar;

    /**
     * 最后一条消息预览文案
     */
    private String lastMessage;

    /**
     * 最后一条消息ID
     */
    private Long lastMessageId;

    /**
     * 最后消息类型：text/image/file/system
     */
    private String lastMessageType;

    /**
     * 最后消息发送人ID
     */
    private Long lastSenderId;

    /**
     * 最后一条消息时间
     */
    private LocalDateTime lastMessageTime;

    /**
     * 未读数
     */
    private Integer unreadCount;

    /**
     * 是否免打扰：0-否，1-是
     */
    private Integer mute;
}
