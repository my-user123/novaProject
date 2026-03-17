package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MessageVO {

    /** 消息ID */
    private Long id;

    /** 所属会话ID */
    private Long conversationId;

    /** 发送者ID */
    private Long senderId;

    /** 消息类型：text/image/file/system */
    private String messageType;

    /** 消息内容 */
    private String content;

    /** 客户端消息ID（幂等） */
    private String clientMsgId;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 消息状态：0-normal，1-recalled，2-deleted */
    private Integer status;
}
