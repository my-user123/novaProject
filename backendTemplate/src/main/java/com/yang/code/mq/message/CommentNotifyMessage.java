package com.yang.code.mq.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 评论通知消息体。
 * replyCommentId 为空表示直接评论文章；不为空表示回复评论。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentNotifyMessage {

    /**
     * 事件唯一ID（用于幂等去重）
     */
    private String eventId;

    /**
     * 触发人ID（发表评论的人）
     */
    private Long actorUserId;

    /**
     * 文章ID
     */
    private Long articleId;

    /**
     * 被回复评论ID，一级评论场景为空
     */
    private Long replyCommentId;

    /**
     * 被回复评论作者ID，一级评论场景为空
     */
    private Long targetUserId;

    /**
     * 事件发生时间
     */
    private LocalDateTime occurredAt;
}
