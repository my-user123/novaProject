package com.yang.code.mq.producer;

import com.yang.code.mq.message.CommentLikeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.yang.code.mq.constant.RabbitMqConstants.COMMENT_LIKE_ROUTING_KEY;
import static com.yang.code.mq.constant.RabbitMqConstants.INTERACTION_EXCHANGE;

@Component
@RequiredArgsConstructor
public class CommentLikeProducer {

    private final RabbitTemplate rabbitTemplate;

    public void sendCommentLikeEvent(Long userId, Long commentId, Integer action) {
        CommentLikeMessage message = CommentLikeMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .userId(userId)
                .commentId(commentId)
                .action(action)
                .occurredAt(LocalDateTime.now())
                .build();

        rabbitTemplate.convertAndSend(
                INTERACTION_EXCHANGE,
                COMMENT_LIKE_ROUTING_KEY,
                message
        );
    }
}
