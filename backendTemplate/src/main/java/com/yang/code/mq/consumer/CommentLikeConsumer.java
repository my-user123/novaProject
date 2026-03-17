package com.yang.code.mq.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rabbitmq.client.Channel;
import com.yang.code.domain.entity.CommentLike;
import com.yang.code.mq.message.CommentLikeMessage;
import com.yang.code.service.CommentLikeService;
import com.yang.code.service.MqEventLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

import static com.yang.code.mq.constant.RabbitMqConstants.COMMENT_LIKE_QUEUE;

/**
 * 评论点赞消息消费者
 *
 * @author yang
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommentLikeConsumer {

	private final CommentLikeService commentLikeService;
	private final MqEventLogService mqEventLogService;

	@RabbitListener(queues = COMMENT_LIKE_QUEUE)
	public void handleCommentLike(CommentLikeMessage message, Channel channel, Message rawMessage)
			throws IOException {
		long tag = rawMessage.getMessageProperties().getDeliveryTag();

		try {
			if (!isValid(message)) {
				log.warn("[CommentLikeConsumer] 非法消息，丢弃: {}", message);
				channel.basicAck(tag, false);
				return;
			}

			boolean firstConsume = mqEventLogService
					.tryMarkProcessed(message.getEventId(), "COMMENT_LIKE");
			if (!firstConsume) {
				channel.basicAck(tag, false);
				return;
			}

			Long userId = message.getUserId();
			Long commentId = message.getCommentId();
			Integer action = message.getAction();

			boolean exists = commentLikeService.getOne(new LambdaQueryWrapper<CommentLike>()
					.eq(CommentLike::getUserId, userId)
					.eq(CommentLike::getCommentId, commentId)) != null;

			if (Integer.valueOf(1).equals(action)) {
				if (!exists) {
					CommentLike commentLike = new CommentLike();
					commentLike.setUserId(userId);
					commentLike.setCommentId(commentId);
					commentLikeService.save(commentLike);
				}
			} else {
				if (exists) {
					commentLikeService.remove(new LambdaQueryWrapper<CommentLike>()
							.eq(CommentLike::getUserId, userId)
							.eq(CommentLike::getCommentId, commentId));
				}
			}

			channel.basicAck(tag, false);
		} catch (Exception e) {
			log.error("[CommentLikeConsumer] 消费失败, message={}", message, e);
			channel.basicNack(tag, false, false);
		}
	}

	private boolean isValid(CommentLikeMessage message) {
		return message != null
				&& message.getEventId() != null
				&& !message.getEventId().trim().isEmpty()
				&& message.getUserId() != null
				&& message.getCommentId() != null
				&& (Integer.valueOf(1).equals(message.getAction())
				|| Integer.valueOf(0).equals(message.getAction()));
	}
}
