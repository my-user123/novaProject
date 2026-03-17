package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会话成员实体。
 */
@Data
@TableName("conversation_member")
public class ConversationMember implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID，自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 会话ID，关联 conversation 表。
     */
    private Long conversationId;

    /**
     * 用户ID，关联用户表。
     */
    private Long userId;

    /**
     * 成员角色：1=群主(owner)，2=管理员(admin)，3=普通成员(member)。
     */
    private Integer role;

    /**
     * 加入会话时间。
     */
    private LocalDateTime joinTime;

    /**
     * 是否被禁言：0=否，1=是。
     */
    private Integer mute;

    /**
     * 最后已读消息ID。
     */
    private Long lastReadMessageId;

    /**
     * 未读消息数。
     */
    private Integer unreadCount;

    /**
     * 未读@消息数。
     */
    private Integer unreadMentionCount;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    private LocalDateTime updateTime;
}
