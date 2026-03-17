package com.yang.code.websocket;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文章互动类通知推送体。
 * <p>
 * 仅用于文章点赞、收藏、评论、评论回复等和文章强相关的场景。
 * </p>
 */
@Data
@Builder
public class WsArticleNotificationPayload {

    /**
     * 通知主键 ID（对应 notification_inbox.id）。
     */
    private Long notificationId;

    /**
     * 事件类型（如 ARTICLE_LIKED）。
     */
    private String eventType;

    /**
     * 业务类型（如 article_like）。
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
     * 文章 ID。
     */
    private Long articleId;

    /**
     * 文章标题。
     */
    private String articleTitle;

    /**
     * 通知文案内容。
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

