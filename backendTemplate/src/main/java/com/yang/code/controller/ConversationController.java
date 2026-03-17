package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.CreateGroupConversationDTO;
import com.yang.code.domain.dto.OpenSingleConversationDTO;
import com.yang.code.domain.vo.ConversationListItemVO;
import com.yang.code.domain.vo.ConversationOpenVO;
import com.yang.code.service.ConversationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 会话相关接口。
 * <p>
 * 1. 获取当前登录用户的会话列表 get
 * 2. 打开单聊会话 get
 * 3. 创建群聊
 * 4. 修改群信息
 * 5. 删除会话
 * 6. 标记已读
 * 7. 静音/取消静音
 * </p>
 */
@RestController
@RequestMapping("/conversation")
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    /**
     * 获取当前登录用户的会话列表。
     *
     * @return 会话列表（按业务层约定的排序返回）
     */
    @GetMapping("/my/list")
    public Result<List<ConversationListItemVO>> myList() {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(conversationService.listMyConversations(currentUserId));
    }


    /**
     * 打开单聊会话。
     * <p>
     * 若与目标用户已存在单聊会话，返回该会话ID；
     * 若不存在（双方从未聊过），返回null。
     * 会话的实际创建时机为第一条消息发送时。
     * </p>
     *
     * @return 会话ID包装对象（conversationId 可能为 null）
     */
    @PostMapping("/single/open")
    public Result<ConversationOpenVO> openSingle(@Valid @RequestBody
                                                 OpenSingleConversationDTO dto) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        Long conversationId = conversationService.getSingleConversation(currentUserId, dto.getTargetUserId());
        return Result.success(new ConversationOpenVO(conversationId));
    }


    /**
     * 创建群聊。
     *
     * @param dto 群名称 + 初始成员ID列表（可以为null）
     *            群聊头像默认给一个 后期可以提供编辑群聊的功能
     * @return 新群聊的会话ID
     */
    @PostMapping("/group/create")
    public Result<ConversationOpenVO> createGroup(
            @Valid @RequestBody CreateGroupConversationDTO dto) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        Long conversationId = conversationService.createGroupConversation(currentUserId, dto);
        return Result.success(new ConversationOpenVO(conversationId));
    }

    /**
     * 标记会话已读。
     * <p>
     * 将当前用户在该会话的 last_read_message_id 更新为最新消息ID，
     * 同时将 unread_count 归零。
     * </p>
     *
     * @param conversationId 会话ID
     */
    @PatchMapping("/{conversationId}/read")
    public Result<Void> markRead(@PathVariable Long conversationId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        conversationService.markConversationRead(currentUserId, conversationId);
        return Result.success();
    }


    /**
     * 切换会话静音状态。
     * <p>
     * 静音后该会话有新消息不推送通知，但仍可正常收发消息。
     * 再次调用则取消静音（toggle 逻辑）。
     * </p>
     *
     * @param conversationId 会话ID
     */
    @PatchMapping("/{conversationId}/mute")
    public Result<Void> toggleMute(@PathVariable Long conversationId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        conversationService.toggleMute(currentUserId, conversationId);
        return Result.success();
    }


}
