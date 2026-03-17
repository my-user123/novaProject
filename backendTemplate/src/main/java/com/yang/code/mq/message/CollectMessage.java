package com.yang.code.mq.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 收藏行为消息体
 * <p>
 * action: 1=点赞, 0=取消点赞
 *
 * @author yang
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollectMessage {

    /**
     * 事件唯一ID（用于幂等去重）
     * 防止同一事件被重复消费导致数据重复写
     */
    private String eventId;

    /**
     * 操作用户ID
     */
    private Long userId;

    /**
     * 接收操作的目标用户 ID (文章作者/被赞的人)
     */
    private Long authorId;

    /**
     * 文章ID
     */
    private Long postId;

    /**
     * 收藏夹ID
     */
    private Long folderId;

    /**
     * 1=收藏, 0=取消收藏
     */
    private Integer action;

    /**
     * 事件发生时间
     */
    private LocalDateTime occurredAt;
}
