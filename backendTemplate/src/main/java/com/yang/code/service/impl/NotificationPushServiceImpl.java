package com.yang.code.service.impl;

import com.yang.code.service.NotificationPushService;
import com.yang.code.websocket.WsArticleNotificationPayload;
import com.yang.code.websocket.WsNotificationPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 基于 STOMP 的通知推送实现。
 * <p>
 * 推送目的地：/user/queue/interaction-notifications。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class NotificationPushServiceImpl implements NotificationPushService {

    /**
     * 用户通知订阅目的地。
     */
    private static final String USER_NOTIFICATION_DEST = "/queue/interaction-notifications";

    private final SimpMessagingTemplate messagingTemplate;

    /**
     * 推送文章点赞通知。
     */
    @Override
    public void pushArticleLike(Long targetUserId,
                                Long notificationId,
                                Long actorUserId,
                                String actorName,
                                Long articleId,
                                String articleTitle,
                                LocalDateTime createdAt) {
        if (targetUserId == null || actorUserId == null) {
            return;
        }

        WsArticleNotificationPayload payload = WsArticleNotificationPayload.builder()
                .notificationId(notificationId)
                .eventType("ARTICLE_LIKED")
                .type("article_like")
                .actorId(actorUserId)
                .actorName(actorName)
                .articleId(articleId)
                .articleTitle(articleTitle)
                .content(actorName + " 赞了你的文章")
                .isRead(false)
                .createdAt(createdAt == null ? LocalDateTime.now() : createdAt)
                .build();

        messagingTemplate.convertAndSendToUser(
                String.valueOf(targetUserId),
                USER_NOTIFICATION_DEST,
                payload
        );
    }

    /**
     * 推送文章收藏通知。
     */
    @Override
    public void pushArticleCollect(Long targetUserId,
                                   Long notificationId,
                                   Long actorUserId,
                                   String actorName,
                                   Long articleId,
                                   String articleTitle,
                                   LocalDateTime createdAt) {
        if (targetUserId == null || actorUserId == null) {
            return;
        }

        WsArticleNotificationPayload payload = WsArticleNotificationPayload.builder()
                .notificationId(notificationId)
                .eventType("ARTICLE_COLLECTED")
                .type("article_collect")
                .actorId(actorUserId)
                .actorName(actorName)
                .articleId(articleId)
                .articleTitle(articleTitle)
                .content(actorName + " 收藏了你的文章")
                .isRead(false)
                .createdAt(createdAt == null ? LocalDateTime.now() : createdAt)
                .build();

        messagingTemplate.convertAndSendToUser(
                String.valueOf(targetUserId),
                USER_NOTIFICATION_DEST,
                payload
        );
    }

    /**
     * 推送文章评论通知。
     */
    @Override
    public void pushArticleComment(Long targetUserId,
                                   Long notificationId,
                                   Long actorUserId,
                                   String actorName,
                                   Long articleId,
                                   String articleTitle,
                                   LocalDateTime createdAt) {
        if (targetUserId == null || actorUserId == null) {
            return;
        }

        WsArticleNotificationPayload payload = WsArticleNotificationPayload.builder()
                .notificationId(notificationId)
                .eventType("ARTICLE_COMMENTED")
                .type("article_comment")
                .actorId(actorUserId)
                .actorName(actorName)
                .articleId(articleId)
                .articleTitle(articleTitle)
                .content(actorName + " 评论了你的文章")
                .isRead(false)
                .createdAt(createdAt == null ? LocalDateTime.now() : createdAt)
                .build();

        messagingTemplate.convertAndSendToUser(
                String.valueOf(targetUserId),
                USER_NOTIFICATION_DEST,
                payload
        );
    }

    /**
     * 推送评论回复通知。
     */
    @Override
    public void pushCommentReply(Long targetUserId,
                                 Long notificationId,
                                 Long actorUserId,
                                 String actorName,
                                 Long articleId,
                                 String articleTitle,
                                 LocalDateTime createdAt) {
        if (targetUserId == null || actorUserId == null) {
            return;
        }

        WsArticleNotificationPayload payload = WsArticleNotificationPayload.builder()
                .notificationId(notificationId)
                .eventType("COMMENT_REPLIED")
                .type("comment_reply")
                .actorId(actorUserId)
                .actorName(actorName)
                .articleId(articleId)
                .articleTitle(articleTitle)
                .content(actorName + " 回复了你的评论")
                .isRead(false)
                .createdAt(createdAt == null ? LocalDateTime.now() : createdAt)
                .build();

        messagingTemplate.convertAndSendToUser(
                String.valueOf(targetUserId),
                USER_NOTIFICATION_DEST,
                payload
        );
    }

    /**
     * 推送群聊邀请通知。
     */
    @Override
    public void pushInviteAsGroup(Long targetUserId,
                                  Long notificationId,
                                  Long actorUserId,
                                  String actorName,
                                  Long conversationId,
                                  String groupName,
                                  LocalDateTime createdAt) {
        if (targetUserId == null || actorUserId == null) {
            return;
        }

        WsNotificationPayload payload = WsNotificationPayload.builder()
                .notificationId(notificationId)
                .eventType("INVITE_AS_GROUP")
                .type("invite_as_group")
                .actorId(actorUserId)
                .actorName(actorName)
                .bizId(conversationId)
                .title(actorName + " 邀请你加入群聊")
                .content(actorName + " 邀请你加入群聊：" + groupName)
                .isRead(false)
                .createdAt(createdAt == null ? LocalDateTime.now() : createdAt)
                .build();

        messagingTemplate.convertAndSendToUser(
                String.valueOf(targetUserId),
                USER_NOTIFICATION_DEST,
                payload
        );
    }
}