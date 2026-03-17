package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConversationInviteVO {
    /**
     * 邀请记录 ID。
     */
    private Long inviteId;

    /**
     * 群聊会话 ID。
     */
    private Long conversationId;

    /**
     * 群聊名称（用于前端展示）。
     */
    private String groupName;

    /**
     * 邀请人用户 ID。
     */
    private Long inviterId;

    /**
     * 邀请人用户名（用于前端展示）。
     */
    private String inviterName;

    /**
     * 邀请状态：0=待处理，1=已接受，2=已拒绝，3=已过期。
     */
    private Integer status;

    /**
     * 过期时间。
     */
    private LocalDateTime expireTime;

    /**
     * 邀请创建时间。
     */
    private LocalDateTime createTime;
}
