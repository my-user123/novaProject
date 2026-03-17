package com.yang.code.mq.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rabbitmq.client.Channel;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.entity.ArticleLike;
import com.yang.code.domain.entity.NotificationInbox;
import com.yang.code.domain.entity.User;
import com.yang.code.mapper.ArticleMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.mq.message.LikeMessage;
import com.yang.code.service.ArticleLikeService;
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

import static com.yang.code.mq.constant.RabbitMqConstants.LIKE_QUEUE;

/**
 * 点赞消息消费者
 * <p>
 * 手动 ACK 策略：
 * - 成功处理：basicAck
 * - 数据非法：basicAck（丢弃）
 * - 系统异常：basicNack(requeue=false) 不重试
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LikeConsumer {

    private final ArticleLikeService articleLikeService;
    private final MqEventLogService mqEventLogService;
    private final ArticleMapper articleMapper;
    private final UserMapper userMapper;
    private final NotificationInboxService notificationInboxService;
    private final NotificationPushService notificationPushService;


    @RabbitListener(queues = LIKE_QUEUE)
    public void handleLike(LikeMessage likeMessage, Channel channel, Message message)
            throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();

        try {
            if (!isValid(likeMessage)) {
                log.warn("[LikeConsumer] 非法消息，丢弃: {}", likeMessage);
                channel.basicAck(tag, false);
                return;
            }

            // 先用 eventId 抢占唯一键，插入失败说明已经处理过
            boolean firstConsume = mqEventLogService.tryMarkProcessed(
                    likeMessage.getEventId(),
                    "LIKE"
            );
            if (!firstConsume) {
                channel.basicAck(tag, false);
                return;
            }

            Long userId = likeMessage.getUserId();
            Long authorId = likeMessage.getAuthorId();
            Long postId = likeMessage.getPostId();
            Integer action = likeMessage.getAction();


            // 再次检查一下 以防万一？？但是感觉也不是很有必要
            boolean exists = articleLikeService.getOne(new LambdaQueryWrapper<ArticleLike>()
                    .eq(ArticleLike::getUserId, userId)
                    .eq(ArticleLike::getArticleId, postId)) != null;

            if (Integer.valueOf(1).equals(action)) {
                if (!exists) {
                    ArticleLike articleLike = new ArticleLike();
                    articleLike.setUserId(userId);
                    articleLike.setArticleId(postId);
                    // 向数据库中插入这条喜欢的记录
                    articleLikeService.save(articleLike);
                    // 推送给对方
                    pushLikeNotification(postId, userId, authorId);
                }
            } else {
                if (exists) {
                    articleLikeService.remove(new LambdaQueryWrapper<ArticleLike>()
                            .eq(ArticleLike::getUserId, userId)
                            .eq(ArticleLike::getArticleId, postId));

                    //取消点赞 不需要推送
                }
            }

            channel.basicAck(tag, false);
        } catch (Exception e) {
            log.error("[LikeConsumer] 消费失败, message={}", likeMessage, e);
            // 这里先不回队列，避免坏消息无限重试。后续可切到死信队列策略。
            // 这里：第二个false 表示是针对单条信息 一般都是false
            // 第三个参数false  表示不重新进入队列了 no  requeue
            // 这时，如果这个队列，也就是被监听的这个队列，配置了死信队列的话，就会把消息传递到死信队列
            // 如果没有配置的话 就会被丢弃
            channel.basicNack(tag, false, false);
        }
    }


    // 推送点赞消息给用户
    private void pushLikeNotification(Long postId, Long actorUserId, Long targetUserId) {
        Article article = articleMapper.selectById(postId);
        if (article == null || article.getAuthorId() == null) {
            return;
        }

        Long authorId = article.getAuthorId();

        if (!authorId.equals(targetUserId)) {
            return;
        }

        // 自己给自己点赞不推送通知
        if (targetUserId.equals(actorUserId)) {
            return;
        }

        User actor = userMapper.selectById(actorUserId);
        // 拼接
        String actorName = actor == null ? "有人" : actor.getUsername();

        //消息持久化到数据库
        NotificationInbox notification = notificationInboxService.createArticleLikeNotification(
                targetUserId,
                actorUserId,
                actorName,
                postId,
                article.getTitle(),
                LocalDateTime.now()
        );


        // 实时推送“文章点赞”事件 方法内部会自动进行组装 WsNotificationPayload 并且返回给前端
        notificationPushService.pushArticleLike(
                targetUserId,
                notification.getId(),
                actorUserId,
                actorName,
                postId,
                article.getTitle(),
                notification.getCreateTime()
        );
    }


    private boolean isValid(LikeMessage likeMessage) {
        return likeMessage != null
                && likeMessage.getEventId() != null
                && !likeMessage.getEventId().trim().isEmpty()
                && likeMessage.getUserId() != null
                && likeMessage.getPostId() != null
                && (Integer.valueOf(1).equals(likeMessage.getAction())
                || Integer.valueOf(0).equals(likeMessage.getAction()));
    }
}
