package com.yang.code.config;

import com.yang.code.mq.constant.RabbitMqConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 基础配置
 * <p>
 * 当前先定义点赞/收藏两条消息链路：
 * Exchange -> Queue -> RoutingKey
 * </p>
 * <ul>
 * <li>Exchange：统一入口，负责按路由键分发消息</li>
 * <li>Queue：具体存放消息，等待消费者处理</li>
 * <li>Binding：将 Queue 与 Exchange 通过 RoutingKey 绑定</li>
 * </ul>
 *
 * @author yang
 */
@Configuration
public class RabbitMQConfig {

    /**
     * 互动业务交换机（Topic 模式）。
     * durable=true: Broker 重启后仍保留交换机
     * autoDelete=false: 没有消费者时也不自动删除
     */
    @Bean
    public TopicExchange interactionExchange() {
        return new TopicExchange(RabbitMqConstants.INTERACTION_EXCHANGE,
                true, false);
    }

    /**
     * 点赞事件队列（持久化）。
     */
    @Bean
    public Queue likeQueue() {
        return new Queue(RabbitMqConstants.LIKE_QUEUE, true);
    }

    /**
     * 收藏事件队列（持久化）。
     */
    @Bean
    public Queue collectQueue() {
        return new Queue(RabbitMqConstants.COLLECT_QUEUE, true);
    }

    /**
     * 评论点赞事件队列（持久化）。
     */
    @Bean
    public Queue commentLikeQueue() {
        return new Queue(RabbitMqConstants.COMMENT_LIKE_QUEUE, true);
    }

    /**
     * 评论通知事件队列（持久化）。
     */
    @Bean
    public Queue commentNotifyQueue() {
        return new Queue(RabbitMqConstants.COMMENT_NOTIFY_QUEUE, true);
    }


    /**
     * 创建群聊事件队列（持久化）
     */
    @Bean
    public Queue inviteAsGroupQueue() {
        return new Queue(RabbitMqConstants.InviteAsGroup_NOTIFY_QUEUE, true);
    }

    /**
     * 点赞路由绑定：interaction.like -> likeQueue
     */
    @Bean
    public Binding likeBinding(Queue likeQueue, TopicExchange interactionExchange) {
        return BindingBuilder.bind(likeQueue)
                .to(interactionExchange)
                // 给这个exchange 和 queue 之间的连接关系进行配置匹配规则
                .with(RabbitMqConstants.LIKE_ROUTING_KEY);
    }

    /**
     * 收藏路由绑定：interaction.collect -> collectQueue
     */
    @Bean
    public Binding collectBinding(Queue collectQueue, TopicExchange interactionExchange) {
        return BindingBuilder.bind(collectQueue)
                .to(interactionExchange)
                .with(RabbitMqConstants.COLLECT_ROUTING_KEY);
    }

    /**
     * 评论点赞路由绑定：interaction.comment.like -> commentLikeQueue
     */
    @Bean
    public Binding commentLikeBinding(Queue commentLikeQueue, TopicExchange interactionExchange) {
        return BindingBuilder.bind(commentLikeQueue)
                .to(interactionExchange)
                .with(RabbitMqConstants.COMMENT_LIKE_ROUTING_KEY);
    }

    /**
     * 评论通知路由绑定：interaction.comment.notify -> commentNotifyQueue
     */
    @Bean
    public Binding commentNotifyBinding(Queue commentNotifyQueue, TopicExchange interactionExchange) {
        return BindingBuilder.bind(commentNotifyQueue)
                .to(interactionExchange)
                .with(RabbitMqConstants.COMMENT_NOTIFY_ROUTING_KEY);
    }


    /**
     * 邀请加入群聊路由绑定：interaction.comment.notify -> commentNotifyQueue
     */
    @Bean
    public Binding inviteAsGroupBinding(
            Queue inviteAsGroupQueue, TopicExchange interactionExchange) {
        return BindingBuilder.bind(inviteAsGroupQueue)
                .to(interactionExchange)
                .with(RabbitMqConstants.InviteAsGroup_ROUTING_KEY);
    }

    /**
     * 统一使用 JSON 序列化消息体，减少手写 byte[] 反序列化代码。
     */
    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
