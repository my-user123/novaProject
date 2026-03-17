package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.dto.SendChatMessageDTO;
import com.yang.code.domain.entity.ChatMessage;
import com.yang.code.domain.entity.Conversation;
import com.yang.code.domain.entity.ConversationMember;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.vo.MessagePageVO;
import com.yang.code.domain.vo.MessageVO;
import com.yang.code.domain.vo.WsChatMessagePayload;
import com.yang.code.mapper.ChatMessageMapper;
import com.yang.code.mapper.ConversationMapper;
import com.yang.code.mapper.ConversationMemberMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.service.ChatMessageService;
import com.yang.code.service.ConversationMessageService;
import com.yang.code.service.ConversationService;
import com.yang.code.service.SingleChatRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 聊天消息业务实现。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatMessageServiceImpl extends ServiceImpl<ChatMessageMapper, ChatMessage>
        implements ChatMessageService {

    private final ConversationMapper conversationMapper;
    private final ConversationMemberMapper conversationMemberMapper;
    private final UserMapper userMapper;
    private final ConversationService conversationService;
    private final ConversationMessageService conversationMessageService;
    private final SingleChatRuleService singleChatRuleService;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * 私聊消息推送目的地。
     */
    private static final String USER_CHAT_DEST = "/queue/chat-messages";
    /**
     * 导出文件中时间字段格式。
     */
    private static final DateTimeFormatter EXPORT_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 分页查询会话消息。
     */
    @Override
    public MessagePageVO listMessages(Long currentUserId, Long conversationId, Long cursorId, Integer size) {
        if (currentUserId == null || conversationId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 仅会话成员可拉取消息。
        ensureMember(conversationId, currentUserId);

        int pageSize = size == null ? 20 : Math.max(1, Math.min(size, 100));

        // 使用 pageSize + 1 查询，便于精确计算 hasMore。
        LambdaQueryWrapper<ChatMessage> wrapper = new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .in(ChatMessage::getStatus, 0, 1)
                .lt(cursorId != null, ChatMessage::getId, cursorId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + (pageSize + 1));

        List<ChatMessage> records = this.list(wrapper);
        boolean hasMore = records.size() > pageSize;
        if (hasMore) {
            // 多查的一条用于判断 hasMore，不回传给前端。
            records = records.subList(0, pageSize);
        }

        // 仅首屏自动已读：进入会话时联动清未读，上拉历史不触发。
        if (cursorId == null) {
            conversationService.markConversationRead(currentUserId, conversationId);
        }

        if (records.isEmpty()) {
            MessagePageVO emptyPage = new MessagePageVO();
            emptyPage.setRecords(List.of());
            emptyPage.setNextCursor(null);
            emptyPage.setHasMore(false);
            return emptyPage;
        }

        // 数据库按 id 倒序取，返回前端改为时间正序，便于渲染。
        Collections.reverse(records);

        List<MessageVO> voList = records.stream()
                .map(message -> toMessageVO(message, currentUserId))
                .toList();

        Long nextCursor = records.stream()
                .map(ChatMessage::getId)
                .min(Long::compareTo)
                .orElse(null);

        MessagePageVO pageVO = new MessagePageVO();
        pageVO.setRecords(voList);
        pageVO.setNextCursor(nextCursor);
        pageVO.setHasMore(hasMore);
        return pageVO;
    }

    /**
     * 发送消息。
     * <p>
     * 单聊首条消息支持 conversationId 为空，通过 targetUserId 自动查找/创建会话。
     * </p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageVO sendMessage(Long currentUserId, SendChatMessageDTO dto) {
        if (currentUserId == null || dto == null) throw new CustomException(ResultCode.BAD_REQUEST);

        // 当前阶段不允许客户端直接发送 system 消息，防止伪造系统通知。
        if ("system".equalsIgnoreCase(dto.getMessageType())) throw new CustomException("不支持发送该类型消息");

        // 发送前先做私聊规则强校验（防止绕过前端直接请求发送接口）。
        Long targetUserIdForRule = resolveTargetUserIdForRule(currentUserId, dto);
        if (targetUserIdForRule != null) {
            singleChatRuleService.assertCanSend(currentUserId, targetUserIdForRule);
        }

        Long conversationId = resolveConversationIdForSend(currentUserId, dto);

        // 幂等防重：同会话+同发送者+同 clientMsgId，重复提交直接返回已有消息。
        ChatMessage exists = this.getOne(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .eq(ChatMessage::getSenderId, currentUserId)
                .eq(ChatMessage::getClientMsgId, dto.getClientMsgId())
                .eq(ChatMessage::getStatus, 0)
                .last("LIMIT 1"));
        if (exists != null) {
            return toMessageVO(exists, currentUserId);
        }

        // 复用统一消息同步链路。
        Long messageId = conversationMessageService.appendMessageAndSyncState(
                conversationId,
                currentUserId,
                dto.getMessageType(),
                dto.getContent(),
                dto.getClientMsgId(),
                // 显式排除当前发送者，避免自己被计入未读（底层服务也会二次兜底排除发送者）。
                List.of(currentUserId)
        );

        ChatMessage message = this.getById(messageId);
        if (message == null) {
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR);
        }

        // 私聊消息发送成功后推进规则状态（例如“对方回复后解锁”）。
        if (targetUserIdForRule != null) {
            singleChatRuleService.onSingleMessageSent(currentUserId, targetUserIdForRule, messageId);
        }
        // 实时推送到会话成员，避免对端必须刷新页面才能看到消息。
        pushMessageToConversationMembers(message);
        return toMessageVO(message, currentUserId);
    }

    /**
     * 导出会话聊天记录 TXT。
     */
    @Override
    public byte[] exportConversationTxt(Long currentUserId, Long conversationId) {
        if (currentUserId == null || conversationId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 仅会话成员允许导出，避免越权下载他人聊天记录。
        ensureMember(conversationId, currentUserId);

        Conversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null) {
            throw new CustomException(ResultCode.NOT_FOUND);
        }

        // 读取会话成员并补全昵称，供导出头信息与消息行展示。
        List<ConversationMember> members = conversationMemberMapper.selectList(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getConversationId, conversationId)
                .orderByAsc(ConversationMember::getJoinTime)
                .orderByAsc(ConversationMember::getId));

        Set<Long> userIds = members.stream()
                .map(ConversationMember::getUserId)
                .collect(Collectors.toSet());

        Map<Long, String> userNameMap = userIds.isEmpty()
                ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername, (a, b) -> a));

        // 导出消息包含“正常 + 撤回”，不包含“删除”消息。
        List<ChatMessage> messages = this.list(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .in(ChatMessage::getStatus, 0, 1)
                .orderByAsc(ChatMessage::getId));

        String exportUserName = userNameMap.getOrDefault(currentUserId, "用户" + currentUserId);
        String conversationName = resolveExportConversationName(conversation, members, userNameMap, currentUserId);
        String conversationType = Integer.valueOf(2).equals(conversation.getType()) ? "群聊" : "单聊";

        List<String> memberNames = new ArrayList<>();
        for (ConversationMember member : members) {
            Long uid = member.getUserId();
            memberNames.add(userNameMap.getOrDefault(uid, "用户" + uid));
        }

        StringBuilder builder = new StringBuilder(4096);
        builder.append("聊天记录导出").append('\n');
        builder.append("会话ID：").append(conversationId).append('\n');
        builder.append("会话类型：").append(conversationType).append('\n');
        builder.append("会话名称：").append(conversationName).append('\n');
        builder.append("导出用户：").append(exportUserName).append('\n');
        builder.append("导出时间：").append(EXPORT_TIME_FORMATTER.format(LocalDateTime.now())).append('\n');
        builder.append("参与成员：").append(String.join("、", memberNames)).append('\n');
        builder.append("--------------------------------------------------").append('\n');

        if (messages.isEmpty()) {
            builder.append("（暂无消息）").append('\n');
        } else {
            for (ChatMessage message : messages) {
                String sendTime = message.getSendTime() == null
                        ? "-"
                        : EXPORT_TIME_FORMATTER.format(message.getSendTime());
                Long senderId = message.getSenderId();
                String senderName;
                if (senderId == null || senderId <= 0) {
                    senderName = "系统";
                } else {
                    senderName = userNameMap.getOrDefault(senderId, "用户" + senderId);
                }
                String content = resolveExportMessageContent(message);
                builder.append('[')
                        .append(sendTime)
                        .append("] ")
                        .append(senderName)
                        .append("：")
                        .append(content)
                        .append('\n');
            }
        }

        return builder.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 解析发送消息所用会话ID。
     */
    private Long resolveConversationIdForSend(Long currentUserId, SendChatMessageDTO dto) {
        if (dto.getConversationId() != null) {
            // 已存在会话路径：校验当前用户是该会话成员。
            ensureMember(dto.getConversationId(), currentUserId);
            return dto.getConversationId();
        }

        // 首条单聊消息路径：conversationId 为空时必须有 targetUserId。
        Long targetUserId = dto.getTargetUserId();
        if (targetUserId == null || targetUserId.equals(currentUserId)) {
            throw new CustomException("首条单聊消息必须提供合法的目标用户");
        }

        User target = userMapper.selectById(targetUserId);
        if (target == null) {
            throw new CustomException(ResultCode.USER_NOT_FOUND);
        }

        Long singleConversationId = conversationService.getSingleConversation(currentUserId, targetUserId);
        if (singleConversationId != null) {
            return singleConversationId;
        }

        // 不存在单聊会话时，创建 type=1 会话并写入双方成员关系。
        Conversation conversation = new Conversation();
        conversation.setType(1);
        conversation.setTitle(null);
        conversation.setAvatar(null);
        conversation.setOwnerId(null);
        conversation.setLastMessageId(null);
        conversation.setLastMessagePreview(null);
        conversation.setLastMessageType(null);
        conversation.setLastSenderId(null);
        conversation.setLastMessageTime(null);
        conversation.setStatus(0);
        conversationMapper.insert(conversation);

        Long conversationId = conversation.getId();
        LocalDateTime now = LocalDateTime.now();

        ConversationMember me = new ConversationMember();
        me.setConversationId(conversationId);
        me.setUserId(currentUserId);
        me.setRole(3);
        me.setJoinTime(now);
        me.setMute(0);
        me.setLastReadMessageId(null);
        me.setUnreadCount(0);
        me.setUnreadMentionCount(0);
        conversationMemberMapper.insert(me);

        ConversationMember peer = new ConversationMember();
        peer.setConversationId(conversationId);
        peer.setUserId(targetUserId);
        peer.setRole(3);
        peer.setJoinTime(now);
        peer.setMute(0);
        peer.setLastReadMessageId(null);
        peer.setUnreadCount(0);
        peer.setUnreadMentionCount(0);
        conversationMemberMapper.insert(peer);

        return conversationId;
    }

    /**
     * 解析本次发送是否属于单聊；若是则返回目标用户ID，否则返回 null。
     */
    private Long resolveTargetUserIdForRule(Long currentUserId, SendChatMessageDTO dto) {
        if (dto.getConversationId() == null) {
            return dto.getTargetUserId();
        }

        // 先校验当前用户属于该会话，避免越权探测会话成员。
        ensureMember(dto.getConversationId(), currentUserId);

        Conversation conversation = conversationMapper.selectById(dto.getConversationId());
        if (conversation == null) {
            throw new CustomException(ResultCode.NOT_FOUND);
        }
        // 仅单聊会话才需要套用单聊规则。
        if (!Integer.valueOf(1).equals(conversation.getType())) {
            return null;
        }

        ConversationMember peer = conversationMemberMapper.selectOne(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getConversationId, dto.getConversationId())
                .ne(ConversationMember::getUserId, currentUserId)
                .last("LIMIT 1"));
        if (peer == null) {
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR);
        }
        return peer.getUserId();
    }

    /**
     * 校验当前用户是否为会话成员。
     */
    private void ensureMember(Long conversationId, Long currentUserId) {
        boolean member = conversationMemberMapper.selectCount(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getConversationId, conversationId)
                .eq(ConversationMember::getUserId, currentUserId)) > 0;
        if (!member) {
            throw new CustomException(ResultCode.FORBIDDEN);
        }
    }

    /**
     * 推送会话消息给会话内所有成员（包含发送者本人，支持多端同步）。
     */
    private void pushMessageToConversationMembers(ChatMessage message) {
        if (message == null || message.getConversationId() == null) {
            return;
        }

        List<Long> userIds = conversationMemberMapper.selectList(new LambdaQueryWrapper<ConversationMember>()
                        .eq(ConversationMember::getConversationId, message.getConversationId()))
                .stream()
                .map(ConversationMember::getUserId)
                .toList();
        if (userIds.isEmpty()) {
            return;
        }

        WsChatMessagePayload payload = WsChatMessagePayload.builder()
                .id(message.getId())
                .conversationId(message.getConversationId())
                .senderId(message.getSenderId())
                .messageType(message.getMessageType())
                .content(message.getContent())
                .clientMsgId(message.getClientMsgId())
                .sendTime(message.getSendTime())
                .status(message.getStatus())
                .build();

        for (Long userId : userIds) {
            try {
                messagingTemplate.convertAndSendToUser(String.valueOf(userId), USER_CHAT_DEST, payload);
            } catch (Exception e) {
                // 推送失败不影响消息主链路，仅记录日志。
                log.warn("推送会话消息失败: userId={}, messageId={}", userId, message.getId(), e);
            }
        }
    }

    /**
     * 实体转VO。
     */
    private MessageVO toMessageVO(ChatMessage message, Long currentUserId) {
        MessageVO vo = new MessageVO();
        vo.setId(message.getId());
        vo.setConversationId(message.getConversationId());
        vo.setSenderId(message.getSenderId());
        vo.setMessageType(message.getMessageType());
        // 撤回消息返回占位文案，不让消息在历史中“消失”。
        if (Integer.valueOf(1).equals(message.getStatus())) {
            if (message.getSenderId() != null && message.getSenderId().equals(currentUserId)) {
                vo.setContent("你撤回了一条消息");
            } else {
                vo.setContent("对方撤回了一条消息");
            }
        } else {
            vo.setContent(message.getContent());
        }
        vo.setClientMsgId(message.getClientMsgId());
        vo.setSendTime(message.getSendTime());
        vo.setStatus(message.getStatus());
        return vo;
    }

    /**
     * 解析导出头部中的会话名称。
     */
    private String resolveExportConversationName(Conversation conversation,
                                                 List<ConversationMember> members,
                                                 Map<Long, String> userNameMap,
                                                 Long currentUserId) {
        if (Integer.valueOf(2).equals(conversation.getType())) {
            String groupTitle = conversation.getTitle();
            return (groupTitle == null || groupTitle.isBlank())
                    ? "群聊#" + conversation.getId()
                    : groupTitle;
        }

        for (ConversationMember member : members) {
            if (!member.getUserId().equals(currentUserId)) {
                return userNameMap.getOrDefault(member.getUserId(), "用户" + member.getUserId());
            }
        }
        return "单聊#" + conversation.getId();
    }

    /**
     * 解析导出消息正文，统一处理撤回、图片、文件等非文本类型。
     */
    private String resolveExportMessageContent(ChatMessage message) {
        if (Integer.valueOf(1).equals(message.getStatus())) {
            return "撤回了一条消息";
        }

        String type = message.getMessageType() == null
                ? "text"
                : message.getMessageType().toLowerCase(Locale.ROOT);

        String content = message.getContent();
        if (content == null) {
            content = "";
        }
        // 导出文件按“单行一条消息”排版，把正文中的换行转义，避免结构混乱。
        content = content
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replace("\n", "\\n");

        return switch (type) {
            case "image" -> "[图片消息]";
            case "file" -> "[文件消息]";
            case "system", "text" -> content;
            default -> content.isBlank() ? "[" + type + "消息]" : content;
        };
    }
}
