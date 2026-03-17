package com.yang.code.mq.constant;

/**
 * RabbitMQ 常量定义
 *
 * @author yang
 */
public final class RabbitMqConstants {

    // 交换机
    public static final String INTERACTION_EXCHANGE = "blog.interaction.exchange";


    // 队列
    public static final String LIKE_QUEUE = "blog.interaction.like.queue";
    public static final String COLLECT_QUEUE = "blog.interaction.collect.queue";
    public static final String COMMENT_LIKE_QUEUE = "blog.interaction.comment-like.queue";
    public static final String COMMENT_NOTIFY_QUEUE = "blog.interaction.comment-notify.queue";
    public static final String InviteAsGroup_NOTIFY_QUEUE = "group.interaction.create.queue";


    // 路由键
    public static final String LIKE_ROUTING_KEY = "interaction.like";
    public static final String COLLECT_ROUTING_KEY = "interaction.collect";
    public static final String COMMENT_LIKE_ROUTING_KEY = "interaction.comment.like";
    public static final String COMMENT_NOTIFY_ROUTING_KEY = "interaction.comment.notify";

    public static final String InviteAsGroup_ROUTING_KEY = "interaction.inviteAsGroup";

    private RabbitMqConstants() {
    }
}
