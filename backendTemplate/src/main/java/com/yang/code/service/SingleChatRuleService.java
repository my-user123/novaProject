package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.SingleChatRule;
import com.yang.code.domain.vo.SingleChatRuleStatusVO;

public interface SingleChatRuleService extends IService<SingleChatRule> {

    /**
     * 查询当前用户对目标用户的单聊规则状态。
     *
     * @param currentUserId 当前用户ID
     * @param targetUserId  目标用户ID
     * @return 规则状态
     */
    SingleChatRuleStatusVO getRuleStatus(Long currentUserId, Long targetUserId);

    /**
     * 发送私聊前强校验。
     *
     * @param currentUserId 当前用户ID
     * @param targetUserId  目标用户ID
     */
    void assertCanSend(Long currentUserId, Long targetUserId);

    /**
     * 私聊消息发送成功后，推进规则状态。
     *
     * @param senderId     发送者ID
     * @param targetUserId 目标用户ID
     * @param messageId    消息ID
     */
    void onSingleMessageSent(Long senderId, Long targetUserId, Long messageId);
}
