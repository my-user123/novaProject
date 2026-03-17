package com.yang.code.domain.vo;

import lombok.Data;

/**
 * 单聊规则状态返回对象。
 */
@Data
public class SingleChatRuleStatusVO {

    /**
     * 目标用户ID。
     */
    private Long targetUserId;

    /**
     * 当前用户是否允许发送下一条私聊消息。
     */
    private Boolean canSend;

    /**
     * 规则状态：0=normal，1=limited，2=blocked。
     */
    private Integer state;

    /**
     * 可读提示文案，前端可直接展示。
     */
    private String tip;
}
