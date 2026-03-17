package com.yang.code.mq.consumer;

import com.rabbitmq.client.Channel;
import com.yang.code.domain.entity.NotificationInbox;
import com.yang.code.domain.entity.User;
import com.yang.code.mapper.UserMapper;
import com.yang.code.mq.message.InviteAsGroupMessage;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.yang.code.mq.constant.RabbitMqConstants.InviteAsGroup_NOTIFY_QUEUE;

/**
 * 邀请加入群聊消费者
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InviteAsGroupConsumer {
    private final MqEventLogService mqEventLogService;
    private final UserMapper userMapper;
    private final NotificationInboxService notificationInboxService;
    private final NotificationPushService notificationPushService;

    @RabbitListener(queues = InviteAsGroup_NOTIFY_QUEUE)
    public void handleInviteAsGroup(InviteAsGroupMessage inviteAsGroupMessage,
                                    Channel channel,
                                    Message message) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        try {
            if (!isValid(inviteAsGroupMessage)) {
                log.warn("[InviteAsGroupConsumer] 非法消息，丢弃: {}", inviteAsGroupMessage);
                channel.basicAck(tag, false);
                return;
            }

            boolean firstConsume = mqEventLogService.tryMarkProcessed(
                    inviteAsGroupMessage.getEventId(),
                    "INVITE_AS_GROUP"
            );
            if (!firstConsume) {
                channel.basicAck(tag, false);
                return;
            }

            List<Long> targetUserIds = inviteAsGroupMessage.getReceiverIdsList().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();

            pushInviteAsGroupNotification(
                    inviteAsGroupMessage.getUserId(),
                    targetUserIds,
                    inviteAsGroupMessage.getConversationId(),
                    inviteAsGroupMessage.getGroupName()
            );
            channel.basicAck(tag, false);
        } catch (Exception e) {
            log.error("[InviteAsGroupConsumer] 消费失败, message={}", inviteAsGroupMessage, e);
            channel.basicNack(tag, false, false);
        }
    }

    private void pushInviteAsGroupNotification(Long actorUserId,
                                               List<Long> targetUserIds,
                                               Long conversationId,
                                               String groupName) {
        List<Long> finalTargetUserIds = targetUserIds.stream()
                // 把自己给去掉
                .filter(uid -> !Objects.equals(uid, actorUserId))
                .collect(Collectors.toList());
        if (finalTargetUserIds.isEmpty()) {
            return;
        }

        User actor = userMapper.selectById(actorUserId);
        String actorName = actor == null ? "有人" : actor.getUsername();


        // 通知持久化到数据库
        Map<Long, NotificationInbox> inboxMap =
                notificationInboxService.createInviteAsGroupNotification(
                        finalTargetUserIds,
                        actorUserId,
                        conversationId,
                        groupName,
                        LocalDateTime.now()
                );

        // 遍历 进行  推送
        for (Long targetUserId : finalTargetUserIds) {
            NotificationInbox notification = inboxMap.get(targetUserId);
            if (notification == null) {
                continue;
            }
            notificationPushService.pushInviteAsGroup(
                    targetUserId,
                    notification.getId(),
                    actorUserId,
                    actorName,
                    conversationId,
                    groupName,
                    notification.getCreateTime()
            );
        }
    }

    private boolean isValid(InviteAsGroupMessage inviteAsGroupMessage) {
        return inviteAsGroupMessage != null
                && inviteAsGroupMessage.getUserId() != null
                && inviteAsGroupMessage.getEventId() != null
                && inviteAsGroupMessage.getConversationId() != null
                && inviteAsGroupMessage.getReceiverIdsList() != null
                && !inviteAsGroupMessage.getReceiverIdsList().isEmpty();
    }
}
