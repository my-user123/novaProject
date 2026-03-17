package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.domain.entity.*;
import com.yang.code.domain.vo.ConversationInviteVO;
import com.yang.code.mapper.*;
import com.yang.code.service.ConversationInviteService;
import com.yang.code.service.ConversationMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 会话邀请业务实现。
 */
@Service
@RequiredArgsConstructor
public class ConversationInviteServiceImpl extends ServiceImpl<ConversationInviteMapper, ConversationInvite>
        implements ConversationInviteService {

    private final ConversationMapper conversationMapper;
    private final ConversationMemberMapper conversationMemberMapper;
    private final NotificationInboxMapper notificationInboxMapper;
    private final ConversationMessageService conversationMessageService;
    private final UserMapper userMapper;

    /**
     * 查询当前用户待处理邀请列表，并补齐邀请人和群聊名称。
     */
    @Override
    public List<ConversationInviteVO> listMyPendingInvites(Long currentUserId) {
        if (currentUserId == null) {
            return List.of();
        }

        // 1) 查询当前用户待处理邀请。
        List<ConversationInvite> invites = this.list(new LambdaQueryWrapper<ConversationInvite>()
                .eq(ConversationInvite::getInviteeId, currentUserId)
                .eq(ConversationInvite::getStatus, 0)
                .orderByDesc(ConversationInvite::getCreateTime)
                .orderByDesc(ConversationInvite::getId));
        if (invites.isEmpty()) {
            return List.of();
        }

        // 2) 批量查询邀请人，避免 N+1。
        List<Long> inviterIds = invites.stream()
                .map(ConversationInvite::getInviterId)
                .distinct()
                .toList();
        Map<Long, User> inviterMap = inviterIds.isEmpty()
                ? Collections.emptyMap()
                : userMapper.selectList(new LambdaQueryWrapper<User>().in(User::getId, inviterIds))
                .stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        // 3) 批量查询会话，拿群聊名称。
        List<Long> conversationIds = invites.stream()
                .map(ConversationInvite::getConversationId)
                .distinct()
                .toList();
        Map<Long, Conversation> conversationMap = conversationIds.isEmpty()
                ? Collections.emptyMap()
                : conversationMapper.selectBatchIds(conversationIds)
                .stream()
                .collect(Collectors.toMap(Conversation::getId, c -> c, (a, b) -> a));

        // 4) 组装返回 VO。
        return invites.stream().map(item -> {
            ConversationInviteVO vo = new ConversationInviteVO();
            vo.setInviteId(item.getId());
            vo.setConversationId(item.getConversationId());
            vo.setInviterId(item.getInviterId());
            vo.setStatus(item.getStatus());
            vo.setExpireTime(item.getExpireTime());
            vo.setCreateTime(item.getCreateTime());

            User inviter = inviterMap.get(item.getInviterId());
            vo.setInviterName(inviter == null ? "未知用户" : inviter.getUsername());

            Conversation conversation = conversationMap.get(item.getConversationId());
            vo.setGroupName(conversation == null ? "未知群聊" : conversation.getTitle());
            return vo;
        }).toList();
    }

    /**
     * 接受邀请：按需入群，更新邀请状态，置已读通知，并写入系统消息。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acceptInvite(Long currentUserId, Long inviteId) {
        ConversationInvite invite = loadOwnedPendingInvite(currentUserId, inviteId);
        if (isExpired(invite)) {
            markExpired(inviteId);
            throw new CustomException("邀请已过期");
        }

        // 校验群聊存在且未关闭。
        Conversation conversation = conversationMapper.selectById(invite.getConversationId());
        if (conversation == null || !Integer.valueOf(2).equals(conversation.getType())) {
            throw new CustomException("群聊不存在或已关闭");
        }

        // 若尚未入群，则补齐成员关系。
        boolean joined = conversationMemberMapper.selectCount(new LambdaQueryWrapper<ConversationMember>()
                .eq(ConversationMember::getConversationId, invite.getConversationId())
                .eq(ConversationMember::getUserId, currentUserId)) > 0;
        if (!joined) {
            ConversationMember member = new ConversationMember();
            member.setConversationId(invite.getConversationId());
            member.setUserId(currentUserId);
            member.setRole(3);
            member.setJoinTime(LocalDateTime.now());
            member.setMute(0);
            member.setUnreadCount(0);
            member.setUnreadMentionCount(0);
            conversationMemberMapper.insert(member);
        }

        // 将该用户在该会话下的全部 pending 邀请统一置为 accepted。
        this.update(new LambdaUpdateWrapper<ConversationInvite>()
                .eq(ConversationInvite::getInviteeId, currentUserId)
                .eq(ConversationInvite::getConversationId, invite.getConversationId())
                .eq(ConversationInvite::getStatus, 0)
                .set(ConversationInvite::getStatus, 1));

        // 接受邀请后，把该会话邀请通知标记为已读。
        markInviteNotificationsRead(currentUserId, invite.getConversationId());

        // 接受入群后，向群里写一条系统消息：xxx 邀请 xxx 加入了群聊。
        appendInviteAcceptedSystemMessage(invite);
    }

    /**
     * 拒绝邀请：更新邀请状态并置已读通知。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectInvite(Long currentUserId, Long inviteId) {
        ConversationInvite invite = loadOwnedPendingInvite(currentUserId, inviteId);
        if (isExpired(invite)) {
            markExpired(inviteId);
            throw new CustomException("邀请已过期");
        }

        this.update(new LambdaUpdateWrapper<ConversationInvite>()
                .eq(ConversationInvite::getId, inviteId)
                .set(ConversationInvite::getStatus, 2));

        // 拒绝后也标记该会话邀请通知为已读。
        markInviteNotificationsRead(currentUserId, invite.getConversationId());
    }

    /**
     * 加载邀请并校验归属和待处理状态。
     */
    private ConversationInvite loadOwnedPendingInvite(Long currentUserId, Long inviteId) {
        if (currentUserId == null || inviteId == null) {
            throw new CustomException("参数不合法");
        }

        ConversationInvite invite = this.getById(inviteId);
        if (invite == null) {
            throw new CustomException("邀请不存在");
        }
        if (!Objects.equals(invite.getInviteeId(), currentUserId)) {
            throw new CustomException("无权操作该邀请");
        }
        if (!Integer.valueOf(0).equals(invite.getStatus())) {
            throw new CustomException("该邀请已处理");
        }
        return invite;
    }

    /**
     * 判断邀请是否过期。
     */
    private boolean isExpired(ConversationInvite invite) {
        return invite.getExpireTime() != null && invite.getExpireTime().isBefore(LocalDateTime.now());
    }

    /**
     * 将邀请状态更新为已过期。
     */
    private void markExpired(Long inviteId) {
        this.update(new LambdaUpdateWrapper<ConversationInvite>()
                .eq(ConversationInvite::getId, inviteId)
                .set(ConversationInvite::getStatus, 3));
    }

    /**
     * 将指定用户在指定群聊下的“邀请入群”通知统一置为已读。
     */
    private void markInviteNotificationsRead(Long currentUserId, Long conversationId) {
        notificationInboxMapper.update(null, new LambdaUpdateWrapper<NotificationInbox>()
                .eq(NotificationInbox::getUserId, currentUserId)
                .eq(NotificationInbox::getType, "invite_as_group")
                .eq(NotificationInbox::getBizId, conversationId)
                .eq(NotificationInbox::getIsRead, 0)
                .set(NotificationInbox::getIsRead, 1)
                .set(NotificationInbox::getReadTime, LocalDateTime.now()));
    }

    /**
     * 写入“邀请进群成功”的系统消息。
     */
    private void appendInviteAcceptedSystemMessage(ConversationInvite invite) {
        User inviter = userMapper.selectById(invite.getInviterId());
        User invitee = userMapper.selectById(invite.getInviteeId());
        String inviterName = inviter == null ? "某成员" : inviter.getUsername();
        String inviteeName = invitee == null ? "某成员" : invitee.getUsername();
        String content = inviterName + " 邀请 " + inviteeName + " 加入了群聊";

        // 复用公共会话消息同步逻辑：
        // 1) 写系统消息；
        // 2) 刷新会话快照；
        // 3) 分发 unread_count（排除“接受者本人”，避免自己的动作给自己加未读）。
        conversationMessageService.appendMessageAndSyncState(
                invite.getConversationId(),
                0L,
                "system",
                content,
                // 客户端幂等id
                null,
                List.of(invite.getInviteeId(), invite.getInviterId())
        );
    }
}