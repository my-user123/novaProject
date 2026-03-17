package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.dto.CreateGroupConversationDTO;
import com.yang.code.domain.entity.Conversation;
import com.yang.code.domain.entity.ConversationInvite;
import com.yang.code.domain.entity.ConversationMember;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.vo.ConversationListItemVO;
import com.yang.code.domain.vo.MyMutualFollowVO;
import com.yang.code.mapper.ChatMessageMapper;
import com.yang.code.mapper.ConversationMapper;
import com.yang.code.mapper.ConversationMemberMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.mq.producer.InviteAsGroupProducer;
import com.yang.code.service.ConversationInviteService;
import com.yang.code.service.ConversationService;
import com.yang.code.service.UserFollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 会话业务实现。
 */
@Service
@RequiredArgsConstructor
public class ConversationServiceImpl extends ServiceImpl<ConversationMapper, Conversation>
        implements ConversationService {

    private final ConversationMemberMapper conversationMemberMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final UserMapper userMapper;
    private final ConversationInviteService conversationInviteService;
    private final InviteAsGroupProducer inviteAsGroupProducer;
    private final UserFollowService userFollowService;

    /**
     * 查询当前用户会话列表。
     */
    @Override
    public List<ConversationListItemVO> listMyConversations(Long currentUserId) {
        if (currentUserId == null) {
            return List.of();
        }

        // 1) 查询当前用户参与的会话成员记录。
        List<ConversationMember> myMemberList = conversationMemberMapper.selectList(
                new LambdaQueryWrapper<ConversationMember>()
                        .eq(ConversationMember::getUserId, currentUserId));
        if (myMemberList.isEmpty()) {
            return List.of();
        }

        Map<Long, ConversationMember> myMemberMap = myMemberList.stream()
                .collect(Collectors.toMap(ConversationMember::getConversationId, item -> item, (a, b) -> a));

        List<Long> myConversationIds = myMemberList.stream()
                .map(ConversationMember::getConversationId)
                .toList();

        // 2) 批量查询会话主体，过滤已关闭会话。
        List<Conversation> conversationList = this.list(
                new LambdaQueryWrapper<Conversation>()
                        .in(Conversation::getId, myConversationIds)
                        .ne(Conversation::getStatus, 2)
                        .orderByDesc(Conversation::getLastMessageTime)
                        .orderByDesc(Conversation::getId));
        if (conversationList.isEmpty()) {
            return List.of();
        }

        // 3) 单聊会话需要补齐对端用户资料。
        List<Long> singleConversationIds = conversationList.stream()
                .filter(c -> c.getType() != null && c.getType() == 1)
                .map(Conversation::getId)
                .toList();

        Map<Long, ConversationMember> peerMemberMap = new HashMap<>();
        if (!singleConversationIds.isEmpty()) {
            peerMemberMap = conversationMemberMapper.selectList(
                            new LambdaQueryWrapper<ConversationMember>()
                                    .in(ConversationMember::getConversationId, singleConversationIds)
                                    .ne(ConversationMember::getUserId, currentUserId))
                    .stream()
                    .collect(Collectors.toMap(ConversationMember::getConversationId, item -> item, (a, b) -> a));
        }

        Set<Long> peerUserIds = peerMemberMap.values().stream()
                .map(ConversationMember::getUserId)
                .collect(Collectors.toSet());

        Map<Long, User> peerUserMap = new HashMap<>();
        if (!peerUserIds.isEmpty()) {
            peerUserMap = userMapper.selectList(new LambdaQueryWrapper<User>().in(User::getId, peerUserIds))
                    .stream()
                    .collect(Collectors.toMap(User::getId, item -> item, (a, b) -> a));
        }

        // 4) 组装会话列表 VO。
        List<ConversationListItemVO> result = new ArrayList<>(conversationList.size());
        for (Conversation conversation : conversationList) {
            ConversationListItemVO vo = new ConversationListItemVO();
            vo.setConversationId(conversation.getId());
            vo.setConversationType(conversation.getType());
            vo.setLastMessageId(conversation.getLastMessageId());
            vo.setLastMessageType(conversation.getLastMessageType());
            vo.setLastMessage(conversation.getLastMessagePreview());
            vo.setLastSenderId(conversation.getLastSenderId());
            vo.setLastMessageTime(conversation.getLastMessageTime());

            ConversationMember myMember = myMemberMap.get(conversation.getId());
            if (myMember != null) {
                vo.setUnreadCount(myMember.getUnreadCount());
                vo.setMute(myMember.getMute());
            }

            if (Integer.valueOf(1).equals(conversation.getType())) {
                ConversationMember peerMember = peerMemberMap.get(conversation.getId());
                if (peerMember != null) {
                    vo.setTargetUserId(peerMember.getUserId());
                    User peerUser = peerUserMap.get(peerMember.getUserId());
                    if (peerUser != null) {
                        vo.setTitle(peerUser.getUsername());
                        vo.setTargetUsername(peerUser.getUsername());
                        vo.setAvatar(peerUser.getAvatar());
                    } else {
                        vo.setTitle("未知用户");
                    }
                }
            } else {
                vo.setTitle(conversation.getTitle());
                vo.setAvatar(conversation.getAvatar());
            }

            result.add(vo);
        }

        return result;
    }

    /**
     * 查询是否存在单聊会话，只查不建。
     */
    @Override
    public Long getSingleConversation(Long currentUserId, Long targetUserId) {
        if (targetUserId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 1) 查询当前用户参与的会话 ID。
        List<Long> myConversationIds = conversationMemberMapper.selectList(
                        new LambdaQueryWrapper<ConversationMember>()
                                .eq(ConversationMember::getUserId, currentUserId))
                .stream()
                .map(ConversationMember::getConversationId)
                .toList();

        if (myConversationIds.isEmpty()) {
            return null;
        }

        // 2) 在这些会话里查对方是否存在。
        ConversationMember peerMember = conversationMemberMapper.selectOne(
                new LambdaQueryWrapper<ConversationMember>()
                        .in(ConversationMember::getConversationId, myConversationIds)
                        .eq(ConversationMember::getUserId, targetUserId)
        );

        return peerMember != null ? peerMember.getConversationId() : null;
    }

    /**
     * 创建群聊。
     */
    @Override
    public Long createGroupConversation(Long currentUserId, CreateGroupConversationDTO dto) {
        String title = dto.getTitle();
        List<Long> memberIds = dto.getMemberIds();

        // 先去重、去空、去掉自己，得到最终邀请名单。
        List<Long> inviteeIds = memberIds == null ? List.of() : memberIds.stream()
                .filter(Objects::nonNull)
                .filter(uid -> !Objects.equals(uid, currentUserId))
                .distinct()
                .toList();

        // 仅允许邀请与当前用户互关的人，避免越权邀请陌生用户。
        if (!inviteeIds.isEmpty()) {
            Set<Long> mutualUserIdSet = userFollowService.findMyMutualFollowers().stream()
                    .map(MyMutualFollowVO::getUserId)
                    .collect(Collectors.toSet());

            List<Long> nonMutualIds = inviteeIds.stream()
                    .filter(uid -> !mutualUserIdSet.contains(uid))
                    .toList();

            if (!nonMutualIds.isEmpty()) {
                throw new CustomException("仅支持邀请互关用户入群");
            }
        }

        // 1) 创建会话主体。
        Conversation conversation = new Conversation();
        conversation.setType(2);
        conversation.setTitle(title);
        conversation.setAvatar(null);
        conversation.setOwnerId(currentUserId);
        conversation.setLastMessageId(null);
        conversation.setLastMessagePreview(null);
        conversation.setLastMessageType(null);
        conversation.setLastSenderId(null);
        conversation.setLastMessageTime(null);
        conversation.setStatus(0);
        this.save(conversation);

        Long conversationId = conversation.getId();

        // 2) 群主自动入群。
        ConversationMember conversationMember = new ConversationMember();
        conversationMember.setConversationId(conversationId);
        conversationMember.setUserId(currentUserId);
        conversationMember.setRole(1);
        conversationMember.setJoinTime(LocalDateTime.now());
        conversationMember.setMute(0);
        conversationMember.setLastReadMessageId(null);
        conversationMember.setUnreadCount(0);
        conversationMember.setUnreadMentionCount(0);
        conversationMemberMapper.insert(conversationMember);

        // 3) 批量写邀请记录并发 MQ 通知。
        if (!inviteeIds.isEmpty()) {
            List<ConversationInvite> list = new ArrayList<>();
            LocalDateTime expireTime = LocalDateTime.now().plusHours(24);
            for (Long memberId : inviteeIds) {
                ConversationInvite conversationInvite = new ConversationInvite();
                conversationInvite.setConversationId(conversationId);
                conversationInvite.setInviterId(currentUserId);
                conversationInvite.setInviteeId(memberId);
                conversationInvite.setStatus(0);
                conversationInvite.setExpireTime(expireTime);
                list.add(conversationInvite);
            }

            conversationInviteService.saveBatch(list);
            inviteAsGroupProducer.inviteAsGroupEvent(currentUserId, inviteeIds, conversationId, title);
        }

        return conversationId;
    }

    /**
     * 标记会话已读。
     */
    @Override
    public void markConversationRead(Long currentUserId, Long conversationId) {
        // 参数校验，避免空参导致误更新。
        if (currentUserId == null || conversationId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 会话不存在时，按资源不存在处理。
        Conversation conversation = this.getById(conversationId);
        if (conversation == null) {
            throw new CustomException(ResultCode.NOT_FOUND);
        }

        // 只允许更新当前用户在该会话中的成员记录，避免把整群成员都清零。
        ConversationMember myMember = conversationMemberMapper.selectOne(
                new LambdaQueryWrapper<ConversationMember>()
                        .eq(ConversationMember::getConversationId, conversationId)
                        .eq(ConversationMember::getUserId, currentUserId)
        );
        if (myMember == null) {
            throw new CustomException(ResultCode.FORBIDDEN);
        }

        // 标记已读：采用“读指针 + 未读计数”模型，不对 chat_message 做全量逐条更新。
        // 这样在大群/长会话下不会产生海量写放大，是 IM 常见设计。
        LambdaUpdateWrapper<ConversationMember> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ConversationMember::getId, myMember.getId());
        wrapper.set(ConversationMember::getUnreadCount, 0);
        wrapper.set(ConversationMember::getUnreadMentionCount, 0);
        wrapper.set(ConversationMember::getLastReadMessageId, conversation.getLastMessageId());
        boolean updated = conversationMemberMapper.update(null, wrapper) > 0;
        if (!updated) {
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 切换会话静音状态（toggle）。
     */
    @Override
    public void toggleMute(Long currentUserId, Long conversationId) {
        // 参数校验，避免空参导致误更新。
        if (currentUserId == null || conversationId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }

        // 仅允许切换当前用户在该会话中的 mute 状态。
        ConversationMember myMember = conversationMemberMapper.selectOne(
                new LambdaQueryWrapper<ConversationMember>()
                        .eq(ConversationMember::getConversationId, conversationId)
                        .eq(ConversationMember::getUserId, currentUserId)
        );
        if (myMember == null) {
            throw new CustomException(ResultCode.FORBIDDEN);
        }

        // toggle：0->1，1->0；异常值统一按开启静音处理。
        Integer currentMute = myMember.getMute();
        int nextMute = Integer.valueOf(1).equals(currentMute) ? 0 : 1;

        LambdaUpdateWrapper<ConversationMember> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ConversationMember::getId, myMember.getId());
        wrapper.set(ConversationMember::getMute, nextMute);
        boolean updated = conversationMemberMapper.update(null, wrapper) > 0;
        if (!updated) {
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR);
        }
    }
}
