package com.yang.code.mq.producer;

import com.yang.code.mq.message.CommentNotifyMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.yang.code.mq.constant.RabbitMqConstants.COMMENT_NOTIFY_ROUTING_KEY;
import static com.yang.code.mq.constant.RabbitMqConstants.INTERACTION_EXCHANGE;

@Component
@RequiredArgsConstructor
public class CommentNotifyProducer {

    private final RabbitTemplate rabbitTemplate;

    public void sendCommentNotifyEvent(Long actorUserId,
                                       Long articleId,
                                       Long replyCommentId,
                                       Long targetUserId,
                                       LocalDateTime occurredAt) {
        CommentNotifyMessage message = CommentNotifyMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .actorUserId(actorUserId)
                .articleId(articleId)
                .replyCommentId(replyCommentId)
                .targetUserId(targetUserId)
                .occurredAt(occurredAt == null ? LocalDateTime.now() : occurredAt)
                .build();

        rabbitTemplate.convertAndSend(
                INTERACTION_EXCHANGE,
                COMMENT_NOTIFY_ROUTING_KEY,
                message
        );
    }
}
