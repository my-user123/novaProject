package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.entity.SingleChatRule;
import com.yang.code.domain.vo.SingleChatRuleStatusVO;
import com.yang.code.mapper.SingleChatRuleMapper;
import com.yang.code.service.SingleChatRuleService;
import com.yang.code.service.UserFollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SingleChatRuleServiceImpl extends ServiceImpl<SingleChatRuleMapper, SingleChatRule>
        implements SingleChatRuleService {

    private final UserFollowService userFollowService;

    /**
     * 状态：正常可发送。
     */
    private static final int STATE_NORMAL = 0;

    /**
     * 状态：受限（等待对方回复解锁）。
     */
    private static final int STATE_LIMITED = 1;

    /**
     * 状态：已拉黑（不可发送）。
     */
    private static final int STATE_BLOCKED = 2;

    @Override
    public SingleChatRuleStatusVO getRuleStatus(Long currentUserId, Long targetUserId) {
        validateUsers(currentUserId, targetUserId);
        return buildStatus(currentUserId, targetUserId);
    }

    @Override
    public void assertCanSend(Long currentUserId, Long targetUserId) {
        SingleChatRuleStatusVO status = getRuleStatus(currentUserId, targetUserId);
        if (!Boolean.TRUE.equals(status.getCanSend())) {
            throw new CustomException(status.getTip());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onSingleMessageSent(Long senderId, Long targetUserId, Long messageId) {
        validateUsers(senderId, targetUserId);

        // 互关用户默认是正常态，不需要维护限制规则。
        if (isMutualFollow(senderId, targetUserId)) {
            return;
        }

        SingleChatRule rule = findRule(senderId, targetUserId);
        LocalDateTime now = LocalDateTime.now();
        if (rule == null) {
            // 未互关首条消息：建立限制规则，等待对方回复后解锁。
            SingleChatRule createRule = new SingleChatRule();
            createRule.setUserA(Math.min(senderId, targetUserId));
            createRule.setUserB(Math.max(senderId, targetUserId));
            createRule.setState(STATE_LIMITED);
            createRule.setFirstSenderId(senderId);
            createRule.setFirstMessageId(messageId);
            createRule.setUnlockedByReply(0);
            createRule.setCreateTime(now);
            createRule.setUpdateTime(now);
            this.save(createRule);
            return;
        }

        // 对方完成回复：从限制态切回正常态。
        if (STATE_LIMITED == nullSafe(rule.getState())
                && nullSafe(rule.getUnlockedByReply()) == 0
                && rule.getFirstSenderId() != null
                && !rule.getFirstSenderId().equals(senderId)) {
            this.updateById(buildReplyUnlockRule(rule, now));
        }
    }

    /**
     * 组装规则状态给前端展示。
     */
    private SingleChatRuleStatusVO buildStatus(Long currentUserId, Long targetUserId) {
        SingleChatRuleStatusVO vo = new SingleChatRuleStatusVO();
        vo.setTargetUserId(targetUserId);

        // 互关用户：直接可发。
        if (isMutualFollow(currentUserId, targetUserId)) {
            vo.setCanSend(true);
            vo.setState(STATE_NORMAL);
            vo.setTip("互关用户，可直接私聊");
            return vo;
        }

        SingleChatRule rule = findRule(currentUserId, targetUserId);
        if (rule == null) {
            // 未互关且无历史规则：允许发送首条消息。
            vo.setCanSend(true);
            vo.setState(STATE_NORMAL);
            vo.setTip("可发送首条消息，后续需等待对方回复解锁");
            return vo;
        }

        int state = nullSafe(rule.getState());
        if (state == STATE_BLOCKED) {
            vo.setCanSend(false);
            vo.setState(STATE_BLOCKED);
            vo.setTip("对方暂不接受私聊消息");
            return vo;
        }

        if (state == STATE_LIMITED
                && nullSafe(rule.getUnlockedByReply()) == 0
                && rule.getFirstSenderId() != null
                && rule.getFirstSenderId().equals(currentUserId)) {
            vo.setCanSend(false);
            vo.setState(STATE_LIMITED);
            vo.setTip("已发送首条消息，请等待对方回复后继续发送");
            return vo;
        }

        vo.setCanSend(true);
        vo.setState(STATE_NORMAL);
        vo.setTip("可发送私聊消息");
        return vo;
    }

    /**
     * 查询一对用户的规则记录（无方向，按 userA/userB 排序存储）。
     */
    private SingleChatRule findRule(Long currentUserId, Long targetUserId) {
        long userA = Math.min(currentUserId, targetUserId);
        long userB = Math.max(currentUserId, targetUserId);
        return this.getOne(new LambdaQueryWrapper<SingleChatRule>()
                .eq(SingleChatRule::getUserA, userA)
                .eq(SingleChatRule::getUserB, userB)
                .last("LIMIT 1"));
    }

    /**
     * 构造“回复解锁”后的更新对象。
     */
    private SingleChatRule buildReplyUnlockRule(SingleChatRule rule, LocalDateTime now) {
        SingleChatRule updateRule = new SingleChatRule();
        updateRule.setId(rule.getId());
        updateRule.setState(STATE_NORMAL);
        updateRule.setUnlockedByReply(1);
        updateRule.setUpdateTime(now);
        return updateRule;
    }

    /**
     * 是否互关。
     */
    private boolean isMutualFollow(Long userIdA, Long userIdB) {
        return userFollowService.checkIsFollowed(userIdA, userIdB)
                && userFollowService.checkIsFollowed(userIdB, userIdA);
    }

    /**
     * 空值保护（默认按 normal/未解锁处理）。
     */
    private int nullSafe(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * 参数校验。
     */
    private void validateUsers(Long currentUserId, Long targetUserId) {
        if (currentUserId == null || targetUserId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }
        if (currentUserId.equals(targetUserId)) {
            throw new CustomException("不能给自己发私聊消息");
        }
    }
}
