package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.entity.ChatMessage;
import com.yang.code.domain.entity.Conversation;
import com.yang.code.domain.entity.ConversationMember;
import com.yang.code.mapper.ChatMessageMapper;
import com.yang.code.mapper.ConversationMapper;
import com.yang.code.mapper.ConversationMemberMapper;
import com.yang.code.service.ConversationMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 会话消息写入与状态同步实现。
 */
@Service
@RequiredArgsConstructor
public class ConversationMessageServiceImpl implements ConversationMessageService {

    private final ChatMessageMapper chatMessageMapper;
    private final ConversationMapper conversationMapper;
    private final ConversationMemberMapper conversationMemberMapper;

    /**
     * 追加消息并同步会话快照与成员未读状态。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long appendMessageAndSyncState(Long conversationId,
                                          Long senderId,
                                          String messageType,
                                          String content,
                                          String clientMessageId,
                                          Collection<Long> unreadExcludeUserIds) {
        if (conversationId == null || messageType == null || content == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        Conversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null) {
            throw new CustomException(ResultCode.NOT_FOUND);
        }

        LocalDateTime now = LocalDateTime.now();

        // 1) 写入 chat_message。
        ChatMessage message = new ChatMessage();
        message.setConversationId(conversationId);
        message.setSenderId(senderId);
        message.setMessageType(messageType);
        message.setContent(content);
        message.setClientMsgId(clientMessageId);
        message.setSendTime(now);
        message.setStatus(0);
        chatMessageMapper.insert(message);

        // 2) 刷新会话快照，保障会话列表可见最新消息。
        Conversation updateConversation = new Conversation();
        updateConversation.setId(conversationId);
        updateConversation.setLastMessageId(message.getId());
        updateConversation.setLastMessageType(messageType);
        updateConversation.setLastMessagePreview(content);
        updateConversation.setLastSenderId(senderId);
        updateConversation.setLastMessageTime(now);
        conversationMapper.updateById(updateConversation);

        // 3) 维护未读计数：非排除用户 unread_count + 1。
        Set<Long> excludeUserIds = new HashSet<>();
        if (unreadExcludeUserIds != null) {
            unreadExcludeUserIds.stream()
                    // 过滤掉 null，避免 SQL 条件包含空值。
                    .filter(Objects::nonNull)
                    // 放入 Set，自动去重。
                    .forEach(excludeUserIds::add);
        }

        // 非系统发送者默认不应给自己加未读。
        if (senderId != null && senderId > 0) {
            excludeUserIds.add(senderId);
        }

        LambdaUpdateWrapper<ConversationMember> unreadWrapper = new LambdaUpdateWrapper<>();
        unreadWrapper.eq(ConversationMember::getConversationId, conversationId);
        if (!excludeUserIds.isEmpty()) {
            unreadWrapper.notIn(ConversationMember::getUserId, excludeUserIds);
        }
        unreadWrapper.setSql("unread_count = unread_count + 1");
        conversationMemberMapper.update(null, unreadWrapper);

        // 4) 若为真实用户发送，发送者自己的会话状态改为已读态。
        if (senderId != null && senderId > 0) {
            conversationMemberMapper.update(null, new LambdaUpdateWrapper<ConversationMember>()
                    .eq(ConversationMember::getConversationId, conversationId)
                    .eq(ConversationMember::getUserId, senderId)
                    .set(ConversationMember::getLastReadMessageId, message.getId())
                    .set(ConversationMember::getUnreadCount, 0)
                    .set(ConversationMember::getUnreadMentionCount, 0));
        }

        return message.getId();
    }
}