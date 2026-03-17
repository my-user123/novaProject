package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会话实体（单聊/群聊统一）。
 */
@Data
@TableName("conversation")
public class Conversation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 1=single, 2=group */
    private Integer type;

    /**
     * 群聊标题，单聊可空
     */
    private String title;

    /**
     * 会话头像（群聊为群头像，单聊可为空或默认）
     */
    private String avatar;

    /** 群主ID，单聊可空 */
    private Long ownerId;

    /** 最后一条消息ID */
    private Long lastMessageId;

    /** 最后一条消息预览文案（用于会话列表快速展示） */
    private String lastMessagePreview;

    /** 最后消息类型：text/image/file/system */
    private String lastMessageType;

    /** 最后一条消息发送人ID */
    private Long lastSenderId;

    /** 最后消息时间 */
    private LocalDateTime lastMessageTime;

    /** 0=normal,1=archived,2=closed */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
