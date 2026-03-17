package com.yang.code.mq.consumer;

import com.rabbitmq.client.Channel;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.entity.NotificationInbox;
import com.yang.code.domain.entity.User;
import com.yang.code.mapper.ArticleMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.mq.message.CommentNotifyMessage;
import com.yang.code.service.MqEventLogService;
import com.yang.code.service.NotificationInboxService;
import com.yang.code.service.NotificationPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Objects;

import static com.yang.code.mq.constant.RabbitMqConstants.COMMENT_NOTIFY_QUEUE;

/**
 * 评论通知消费者。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommentNotifyConsumer {

    private final MqEventLogService mqEventLogService;
    private final ArticleMapper articleMapper;
    private final UserMapper userMapper;
    private final NotificationInboxService notificationInboxService;
    private final NotificationPushService notificationPushService;

    @RabbitListener(queues = COMMENT_NOTIFY_QUEUE)
    public void handleCommentNotify(CommentNotifyMessage message, Channel channel, Message rawMessage)
            throws IOException {
        long tag = rawMessage.getMessageProperties().getDeliveryTag();

        try {
            if (!isValid(message)) {
                log.warn("[CommentNotifyConsumer] 非法消息，丢弃: {}", message);
                channel.basicAck(tag, false);
                return;
            }

            boolean firstConsume = mqEventLogService.tryMarkProcessed(message.getEventId(), "COMMENT_NOTIFY");
            if (!firstConsume) {
                channel.basicAck(tag, false);
                return;
            }

            Article article = articleMapper.selectById(message.getArticleId());
            if (article == null) {
                channel.basicAck(tag, false);
                return;
            }

            Long actorUserId = message.getActorUserId();
            Long targetUserId = message.getReplyCommentId() == null ? article.getAuthorId() : message.getTargetUserId();
            if (targetUserId == null || Objects.equals(targetUserId, actorUserId)) {
                channel.basicAck(tag, false);
                return;
            }

            User actor = userMapper.selectById(actorUserId);
            String actorName = actor == null ? "有人" : actor.getUsername();
            LocalDateTime occurredAt = message.getOccurredAt() == null ? LocalDateTime.now() : message.getOccurredAt();

            NotificationInbox notification;
            if (message.getReplyCommentId() == null) {
                notification = notificationInboxService.createArticleCommentNotification(
                        targetUserId,
                        actorUserId,
                        actorName,
                        message.getArticleId(),
                        article.getTitle(),
                        occurredAt
                );
                notificationPushService.pushArticleComment(
                        targetUserId,
                        notification.getId(),
                        actorUserId,
                        actorName,
                        message.getArticleId(),
                        article.getTitle(),
                        notification.getCreateTime()
                );
            } else {
                notification = notificationInboxService.createCommentReplyNotification(
                        targetUserId,
                        actorUserId,
                        actorName,
                        message.getArticleId(),
                        article.getTitle(),
                        occurredAt
                );
                notificationPushService.pushCommentReply(
                        targetUserId,
                        notification.getId(),
                        actorUserId,
                        actorName,
                        message.getArticleId(),
                        article.getTitle(),
                        notification.getCreateTime()
                );
            }

            channel.basicAck(tag, false);
        } catch (Exception e) {
            log.error("[CommentNotifyConsumer] 消费失败, message={}", message, e);
            channel.basicNack(tag, false, false);
        }
    }

    private boolean isValid(CommentNotifyMessage message) {
        return message != null
                && message.getEventId() != null
                && !message.getEventId().trim().isEmpty()
                && message.getActorUserId() != null
                && message.getArticleId() != null;
    }
}
