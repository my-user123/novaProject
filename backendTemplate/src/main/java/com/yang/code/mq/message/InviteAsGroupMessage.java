package com.yang.code.mq.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 邀请加入群聊行为消息体
 * <p>
 *
 * @author yang
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InviteAsGroupMessage {

    /**
     * 事件唯一ID（用于幂等去重）
     * 防止同一事件被重复消费导致数据重复写
     */
    private String eventId;

    /**
     * 当前主动发起操作的用户的ID
     */
    private Long userId;

    /**
     * 接收操作的目标用户 ID (文章作者/被赞的人)
     */
    private List<Long> receiverIdsList;

    /**
     * 事件发生时间
     */
    private LocalDateTime occurredAt;


    /**
     * 会话号
     */
    private Long conversationId;


    /**
     * 群聊名称
     */
    private String groupName;

}
