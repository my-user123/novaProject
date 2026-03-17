package com.yang.code.mq.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 评论点赞行为消息体
 * action: 1=点赞, 0=取消点赞
 *
 * @author yang
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentLikeMessage {

    /**
     * 事件唯一ID（用于幂等去重）
     */
    private String eventId;

    /**
     * 操作用户ID
     */
    private Long userId;

    /**
     * 评论ID
     */
    private Long commentId;

    /**
     * 1=点赞, 0=取消点赞
     */
    private Integer action;

    /**
     * 事件发生时间
     */
    private LocalDateTime occurredAt;
}
