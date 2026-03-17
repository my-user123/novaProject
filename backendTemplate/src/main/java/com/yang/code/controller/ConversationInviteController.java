package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.vo.ConversationInviteVO;
import com.yang.code.service.ConversationInviteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 会话邀请接口控制器。
 * <p>
 * 提供被邀请人查看与处理群聊邀请的接口。
 * </p>
 */
@RestController
@RequestMapping("/conversation/invite")
@RequiredArgsConstructor
public class ConversationInviteController {

    private final ConversationInviteService conversationInviteService;

    /**
     * 查询当前登录用户的待处理邀请列表。
     *
     * @return 待处理邀请列表
     */

    @GetMapping("/my/pending")
    public Result<List<ConversationInviteVO>> myPendingInvites() {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(conversationInviteService.listMyPendingInvites(currentUserId));
    }

    /**
     * 接受当前登录用户名下的一条邀请。
     *
     * @param inviteId 邀请记录 ID
     * @return 空成功响应
     */
    @PostMapping("/{inviteId}/accept")
    public Result<Void> accept(@PathVariable Long inviteId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        conversationInviteService.acceptInvite(currentUserId, inviteId);
        return Result.success();
    }

    /**
     * 拒绝当前登录用户名下的一条邀请。
     *
     * @param inviteId 邀请记录 ID
     * @return 空成功响应
     */
    @PostMapping("/{inviteId}/reject")
    public Result<Void> reject(@PathVariable Long inviteId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        conversationInviteService.rejectInvite(currentUserId, inviteId);
        return Result.success();
    }
}
