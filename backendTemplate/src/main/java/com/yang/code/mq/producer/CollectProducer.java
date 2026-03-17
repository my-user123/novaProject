package com.yang.code.mq.producer;

import com.yang.code.mq.message.CollectMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.yang.code.mq.constant.RabbitMqConstants.COLLECT_ROUTING_KEY;
import static com.yang.code.mq.constant.RabbitMqConstants.INTERACTION_EXCHANGE;

@Component
@RequiredArgsConstructor
public class CollectProducer {
    private final RabbitTemplate rabbitTemplate;

    public void sendCollectEvent(Long userId, Long articleId, Integer action, Long folderId) {
        CollectMessage collectMessage = CollectMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .userId(userId)
                .postId(articleId)
                .folderId(folderId)
                .action(action)
                .occurredAt(LocalDateTime.now())
                .build();

        rabbitTemplate.convertAndSend(
                INTERACTION_EXCHANGE,
                COLLECT_ROUTING_KEY,
                collectMessage
        );
    }
}
