package com.yang.code.mq.producer;

import com.yang.code.mq.message.InviteAsGroupMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static com.yang.code.mq.constant.RabbitMqConstants.INTERACTION_EXCHANGE;
import static com.yang.code.mq.constant.RabbitMqConstants.InviteAsGroup_ROUTING_KEY;

@Component
@RequiredArgsConstructor
public class InviteAsGroupProducer {
    private final RabbitTemplate rabbitTemplate;

    public void inviteAsGroupEvent(
            Long currentUserId,
            List<Long> receiverIdsList,
            Long conversationId,
            String groupName
    ) {
        InviteAsGroupMessage inviteAsGroupMessage = new InviteAsGroupMessage();
        inviteAsGroupMessage.setEventId(UUID.randomUUID().toString());
        inviteAsGroupMessage.setUserId(currentUserId);
        inviteAsGroupMessage.setReceiverIdsList(receiverIdsList);
        inviteAsGroupMessage.setOccurredAt(LocalDateTime.now());
        inviteAsGroupMessage.setConversationId(conversationId);
        inviteAsGroupMessage.setGroupName(groupName);

        rabbitTemplate.convertAndSend(
                INTERACTION_EXCHANGE, // 发送给这个交换机
                InviteAsGroup_ROUTING_KEY,// 路由键
                inviteAsGroupMessage   // 消息
        );
    }

}
