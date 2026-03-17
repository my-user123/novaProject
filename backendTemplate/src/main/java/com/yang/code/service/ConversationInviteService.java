package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.ConversationInvite;
import com.yang.code.domain.vo.ConversationInviteVO;

import java.util.List;

public interface ConversationInviteService extends IService<ConversationInvite> {

    /**
     * 查询当前用户的待处理邀请。
     *
     * @param currentUserId 当前登录用户 ID
     * @return 邀请视图对象列表
     */
    List<ConversationInviteVO> listMyPendingInvites(Long currentUserId);

    /**
     * 接受一条待处理邀请。
     *
     * @param currentUserId 当前登录用户 ID
     * @param inviteId      邀请 ID
     */
    void acceptInvite(Long currentUserId, Long inviteId);

    /**
     * 拒绝一条待处理邀请。
     *
     * @param currentUserId 当前登录用户 ID
     * @param inviteId      邀请 ID
     */
    void rejectInvite(Long currentUserId, Long inviteId);
}
