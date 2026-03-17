package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.entity.ChatMessage;
import com.yang.code.domain.entity.Conversation;
import com.yang.code.domain.entity.ConversationMember;
import com.yang.code.domain.entity.MessageReadReceipt;
import com.yang.code.domain.vo.MessageReadUserVO;
import com.yang.code.mapper.MessageReadReceiptMapper;
import com.yang.code.mapper.ConversationMapper;
import com.yang.code.service.ChatMessageService;
import com.yang.code.service.ConversationMemberService;
import com.yang.code.service.MessageReadReceiptService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 消息已读回执业务实现。
 */
@Service
@RequiredArgsConstructor
public class MessageReadReceiptServiceImpl extends ServiceImpl<MessageReadReceiptMapper, MessageReadReceipt>
        implements MessageReadReceiptService {

    private final ConversationMemberService conversationMemberService;
    private final ChatMessageService chatMessageService;
    private final ConversationMapper conversationMapper;

    /**
     * 写入当前用户对某条消息的已读回执。
     */
    @Override
    public void ackRead(Long currentUserId, Long conversationId, Long messageId) {
        if (currentUserId == null || conversationId == null || messageId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 校验消息存在且属于目标会话。
        ChatMessage chatMessage = requireMessage(messageId);
        if (!Objects.equals(chatMessage.getConversationId(), conversationId)) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 权限：当前用户必须是该会话成员。
        ensureConversationMember(currentUserId, conversationId);

        // 幂等写入回执记录：同一用户同一消息仅保留一条。
        MessageReadReceipt exists = this.getOne(new LambdaQueryWrapper<MessageReadReceipt>()
                .eq(MessageReadReceipt::getMessageId, messageId)
                .eq(MessageReadReceipt::getUserId, currentUserId)
                .last("LIMIT 1"));
        if (exists == null) {
            MessageReadReceipt receipt = new MessageReadReceipt();
            receipt.setMessageId(messageId);
            receipt.setUserId(currentUserId);
            receipt.setReadTime(LocalDateTime.now());
            this.save(receipt);
        }

        // 推进会话已读指针：只允许前进，禁止被旧消息回执回退。
        LambdaUpdateWrapper<ConversationMember> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ConversationMember::getUserId, currentUserId)
                .eq(ConversationMember::getConversationId, conversationId)
                .setSql("last_read_message_id = CASE " +
                        "WHEN last_read_message_id IS NULL OR last_read_message_id < " + messageId + " " +
                        "THEN " + messageId + " ELSE last_read_message_id END");

        // 若读到了会话最新消息，则把未读计数归零。
        Long latestMessageId = findLatestMessageId(conversationId);
        if (latestMessageId != null && messageId >= latestMessageId) {
            wrapper.set(ConversationMember::getUnreadCount, 0);
            wrapper.set(ConversationMember::getUnreadMentionCount, 0);
        }

        boolean updated = conversationMemberService.update(null, wrapper);
        if (!updated) {
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 查询某条消息的已读人数。
     */
    @Override
    public Long countReaders(Long currentUserId, Long messageId) {
        if (currentUserId == null || messageId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        ChatMessage chatMessage = requireMessage(messageId);
        Long conversationId = chatMessage.getConversationId();

        // 权限：仅会话成员可查询读数。
        ensureConversationMember(currentUserId, conversationId);

        // 统一口径：按会话成员“读指针 >= 消息ID”判断是否已读，和 markConversationRead 保持一致。
        return conversationMemberService.count(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getConversationId, conversationId)
                .ge(ConversationMember::getLastReadMessageId, messageId));
    }

    /**
     * 查询某条消息的已读用户列表。
     */
    @Override
    public List<MessageReadUserVO> listReaders(Long currentUserId, Long messageId, Integer size) {
        if (currentUserId == null || messageId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        ChatMessage chatMessage = requireMessage(messageId);
        Long conversationId = chatMessage.getConversationId();

        // 权限：仅会话成员可查询已读用户列表。
        ensureConversationMember(currentUserId, conversationId);

        int pageSize = size == null ? 20 : Math.max(1, Math.min(size, 100));
        List<ConversationMember> readers = conversationMemberService.list(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getConversationId, conversationId)
                .ge(ConversationMember::getLastReadMessageId, messageId)
                // 按成员行更新时间倒序近似展示“最近读过”的用户（精确读时刻需要单独的回执明细体系）。
                .orderByDesc(ConversationMember::getUpdateTime)
                .last("LIMIT " + pageSize));

        if (readers.isEmpty()) {
            return List.of();
        }

        return readers.stream().map(item -> {
            MessageReadUserVO vo = new MessageReadUserVO();
            vo.setUserId(item.getUserId());
            vo.setReadTime(item.getUpdateTime());
            return vo;
        }).toList();
    }

    /**
     * 查询单聊会话中“对方”的已读指针。
     */
    @Override
    public Long getSinglePeerLastReadMessageId(Long currentUserId, Long conversationId) {
        if (currentUserId == null || conversationId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 权限：当前用户必须是会话成员。
        ensureConversationMember(currentUserId, conversationId);

        Conversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null) {
            throw new CustomException(ResultCode.NOT_FOUND);
        }
        // 仅单聊有“对方读指针”语义；群聊直接返回 null。
        if (!Integer.valueOf(1).equals(conversation.getType())) {
            return null;
        }

        ConversationMember peerMember = conversationMemberService.getOne(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getConversationId, conversationId)
                .ne(ConversationMember::getUserId, currentUserId)
                .last("LIMIT 1"));
        if (peerMember == null) {
            return null;
        }
        return peerMember.getLastReadMessageId();
    }

    /**
     * 校验消息存在。
     */
    private ChatMessage requireMessage(Long messageId) {
        ChatMessage chatMessage = chatMessageService.getById(messageId);
        if (chatMessage == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }
        return chatMessage;
    }

    /**
     * 校验当前用户是否为会话成员。
     */
    private void ensureConversationMember(Long currentUserId, Long conversationId) {
        ConversationMember member = conversationMemberService.getOne(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getUserId, currentUserId)
                .eq(ConversationMember::getConversationId, conversationId)
                .last("LIMIT 1"));
        if (member == null) {
            throw new CustomException(ResultCode.FORBIDDEN);
        }
    }

    /**
     * 查询会话最新消息ID（仅统计正常消息）。
     */
    private Long findLatestMessageId(Long conversationId) {
        ChatMessage latest = chatMessageService.getOne(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .eq(ChatMessage::getStatus, 0)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT 1"));
        return latest == null ? null : latest.getId();
    }
}
