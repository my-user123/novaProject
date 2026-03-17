package com.yang.code.mq.producer;

import com.yang.code.mq.message.LikeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.yang.code.mq.constant.RabbitMqConstants.INTERACTION_EXCHANGE;
import static com.yang.code.mq.constant.RabbitMqConstants.LIKE_ROUTING_KEY;

@Component
@RequiredArgsConstructor
public class LikeProducer {
    private final RabbitTemplate rabbitTemplate;

    public void sendLikeEvent(Long userId, Long authorId, Long articleId, Integer action) {
        LikeMessage likeMessage = LikeMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .userId(userId)
                .authorId(authorId)
                .postId(articleId)
                .action(action)
                .occurredAt(LocalDateTime.now())
                .build();
        rabbitTemplate.convertAndSend(
                INTERACTION_EXCHANGE, // 发送给这个交换机
                LIKE_ROUTING_KEY,// 路由键
                likeMessage   // 消息
        );
    }

}
