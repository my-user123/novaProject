package com.yang.code.mq.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.rabbitmq.client.Channel;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.domain.entity.*;
import com.yang.code.mapper.ArticleMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.mq.message.CollectMessage;
import com.yang.code.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.io.IOException;
import java.time.LocalDateTime;

import static com.yang.code.mq.constant.RabbitMqConstants.COLLECT_QUEUE;

/**
 * 收藏消息消费者
 * <p>
 * 手动 ACK 策略：
 * - 成功处理：basicAck
 * - 数据非法：basicAck（丢弃）
 * - 系统异常：basicNack(requeue=false) 不重试 没有死信队列 直接丢弃
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CollectConsumer {

    private final FavoriteItemService favoriteItemService;
    private final FavoriteFolderService favoriteFolderService;
    private final MqEventLogService mqEventLogService;
    private final ArticleMapper articleMapper;
    private final UserMapper userMapper;
    private final NotificationInboxService notificationInboxService;
    private final NotificationPushService notificationPushService;
    private final RedisTemplate<String, Object> redisTemplate;


    @RabbitListener(queues = COLLECT_QUEUE)
    @Transactional(rollbackFor = Exception.class)
    public void handleCollect(CollectMessage collectMessage, Channel channel, Message message)
            throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();

        try {
            if (!isValid(collectMessage)) {
                log.warn("[CollectConsumer] 非法消息，丢弃: {}", collectMessage);
                channel.basicAck(tag, false);
                return;
            }

            // 先用 eventId 抢占唯一键，插入失败说明已经处理过
            boolean firstConsume = mqEventLogService.tryMarkProcessed(
                    collectMessage.getEventId(),
                    "COLLECT"
            );
            if (!firstConsume) {
                channel.basicAck(tag, false);
                return;
            }

            // 主动的人
            Long userId = collectMessage.getUserId();
            Long postId = collectMessage.getPostId();
            Long folderId = collectMessage.getFolderId();
            Integer action = collectMessage.getAction();

            // double check
            FavoriteItem existingItem = favoriteItemService.
                    getOne(new LambdaQueryWrapper<FavoriteItem>()
                            .eq(FavoriteItem::getUserId, userId)
                            .eq(FavoriteItem::getArticleId, postId));

            if (Integer.valueOf(1).equals(action)) {
                if (existingItem == null) {
                    FavoriteItem favoriteItem = new FavoriteItem();
                    favoriteItem.setUserId(userId);
                    favoriteItem.setArticleId(postId);
                    favoriteItem.setFolderId(folderId);
                    boolean created = favoriteItemService.save(favoriteItem);
                    if (created) {
                        // 关于收藏夹下面的文章数量
                        if (folderId != null) {
                            incrementFolderCount(folderId);
                        }
                        updateCollectStatsInRedis(postId, 1);
                        // 收藏结束 发送消息给前端
                        // 推送给对方
                        pushCollectNotification(postId, userId);
                    }
                }
            } else {
                // 取消收藏
                if (existingItem != null) {
                    boolean removed = favoriteItemService.removeById(existingItem.getId());
                    if (removed) {
                        Long realFolderId = existingItem.getFolderId();
                        if (realFolderId != null) {
                            decrementFolderCount(realFolderId);
                        }
                        updateCollectStatsInRedis(postId, -1);
                    }
                }
            }
            channel.basicAck(tag, false);
        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            log.error("[CollectConsumer] 消费失败, message={}", collectMessage, e);
            // 这里先不回队列，避免坏消息无限重试。后续可切到死信队列策略。
            channel.basicNack(tag, false, false);
        }
    }

    private void pushCollectNotification(Long postId, Long actorUserId) {
        Article article = articleMapper.selectById(postId);
        if (article == null || article.getAuthorId() == null) {
            return;
        }

        Long targetUserId = article.getAuthorId();
        // 自己给自己收藏 不推送通知
        if (targetUserId.equals(actorUserId)) {
            return;
        }

        User actor = userMapper.selectById(actorUserId);
        // 拼接
        String actorName = actor == null ? "有人" : actor.getUsername();

        //消息持久化到数据库 会有主键回显
        NotificationInbox notification = notificationInboxService.
                createArticleCollectNotification(
                        targetUserId,
                        actorUserId,
                        actorName,
                        postId,
                        article.getTitle(),
                        LocalDateTime.now()
                );

        // 发送通知
        // 实时推送“文章点赞”事件 方法内部会自动进行组装 WsNotificationPayload 并且返回给前端
        notificationPushService.pushArticleCollect(
                targetUserId,
                notification.getId(),
                actorUserId,
                actorName,
                postId,
                article.getTitle(),
                notification.getCreateTime()
        );
    }

    private boolean isValid(CollectMessage collectMessage) {
        return collectMessage != null
                && collectMessage.getEventId() != null
                && !collectMessage.getEventId().trim().isEmpty()
                && collectMessage.getUserId() != null
                && collectMessage.getPostId() != null
                && (Integer.valueOf(1).equals(collectMessage.getAction())
                || Integer.valueOf(0).equals(collectMessage.getAction()));
    }

    private void incrementFolderCount(Long folderId) {
        LambdaUpdateWrapper<FavoriteFolder> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(com.yang.code.domain.entity.FavoriteFolder::getId, folderId);
        updateWrapper.setSql("article_count = article_count + 1");
        favoriteFolderService.update(updateWrapper);
    }

    private void decrementFolderCount(Long folderId) {
        LambdaUpdateWrapper<FavoriteFolder> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(com.yang.code.domain.entity.FavoriteFolder::getId, folderId);
        updateWrapper.setSql("article_count = GREATEST(0, article_count - 1)");
        favoriteFolderService.update(updateWrapper);
    }

    private void updateCollectStatsInRedis(Long articleId, int delta) {
        redisTemplate.opsForSet().add(RedisKeyConstants.POST_DIRTY_SET, String.valueOf(articleId));
        redisTemplate.opsForHash().increment(RedisKeyConstants.postDelta(articleId), "collect_count", delta);
        if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.postStats(articleId)))) {
            redisTemplate.opsForHash().increment(RedisKeyConstants.postStats(articleId), "collect_count", delta);
        }
    }
}
