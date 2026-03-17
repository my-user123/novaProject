package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.CreateGroupConversationDTO;
import com.yang.code.domain.entity.Conversation;
import com.yang.code.domain.vo.ConversationListItemVO;

import java.util.List;

public interface ConversationService extends IService<Conversation> {

    /**
     * 获取当前用户的会话列表。
     *
     * @param currentUserId 当前登录用户ID
     * @return 会话列表VO，按最后消息时间倒序排列
     */
    List<ConversationListItemVO> listMyConversations(Long currentUserId);

    /**
     * 查询两个用户之间是否存在单聊会话。
     * <p>
     * 只查不创建，双方从未聊过则返回 null。
     * 会话的实际创建时机为第一条消息发送时。
     * </p>
     *
     * @param currentUserId 当前登录用户ID
     * @param targetUserId  目标用户ID
     * @return 会话ID，不存在则返回 null
     */
    Long getSingleConversation(Long currentUserId, Long targetUserId);

    /**
     * 创建群聊会话。
     * <p>
     * 创建者自动成为群主（role=owner），
     * dto 中的初始成员列表批量写入 conversation_member 表。
     * </p>
     *
     * @param currentUserId 当前登录用户ID（群主）
     * @param dto           群名称 + 初始成员ID列表
     * @return 新群聊的会话ID
     */
    Long createGroupConversation(Long currentUserId, CreateGroupConversationDTO dto);


    /**
     * 标记会话已读。
     * <p>
     * 将当前用户在 conversation_member 表中的
     * last_read_message_id 更新为该会话最新消息ID，
     * 同时将 unread_count 归零。
     * 不对 chat_message 历史记录逐条回写“已读”，避免大数据量场景写放大。
     * </p>
     *
     * @param currentUserId  当前登录用户ID
     * @param conversationId 要标记已读的会话ID
     */
    void markConversationRead(Long currentUserId, Long conversationId);

    /**
     * 切换会话静音状态（toggle）。
     * <p>
     * mute=0 → 调用后变为 1（静音）：有新消息不推送通知；
     * mute=1 → 调用后变为 0（取消静音）：恢复正常通知。
     * 操作的是 conversation_member 表中当前用户那行，不影响其他成员。
     * </p>
     *
     * @param currentUserId  当前登录用户ID
     * @param conversationId 目标会话ID
     */
    void toggleMute(Long currentUserId, Long conversationId);
}
