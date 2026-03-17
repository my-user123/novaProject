package com.yang.code.websocket;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用通知推送体。
 * <p>
 * 用于非文章专用的通知场景（如群聊邀请），避免复用文章字段造成语义混乱。
 * </p>
 */
@Data
@Builder
public class WsNotificationPayload {

    /**
     * 通知主键 ID（对应 notification_inbox.id）。
     */
    private Long notificationId;

    /**
     * 事件类型（如 INVITE_AS_GROUP）。
     */
    private String eventType;

    /**
     * 业务类型（如 invite_as_group）。
     */
    private String type;

    /**
     * 触发方用户 ID。
     */
    private Long actorId;

    /**
     * 触发方用户名。
     */
    private String actorName;

    /**
     * 业务对象 ID（例如群聊会话 ID）。
     */
    private Long bizId;

    /**
     * 通知标题（可选）。
     */
    private String title;

    /**
     * 通知内容。
     */
    private String content;

    /**
     * 是否已读。
     */
    private Boolean isRead;

    /**
     * 通知创建时间。
     */
    private LocalDateTime createdAt;
}