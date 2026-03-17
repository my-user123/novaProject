package com.yang.code.service;

import java.util.Collection;

/**
 * 会话消息写入与状态同步服务。
 */
public interface ConversationMessageService {

    /**
     * 追加一条消息，并同步会话快照与成员未读状态。
     * <p>
     * 当前约定：
     * 1. 不处理 @ 提及逻辑；
     * 2. 非系统发送者（senderId > 0）会自动加入“未读排除名单”；
     * 3. 仅做 unread_count 统计，不做 unread_mention_count 增量。
     * </p>
     *
     * @param conversationId       会话 ID
     * @param senderId             发送者 ID（系统消息可传 0）
     * @param messageType          消息类型，如 text/system
     * @param content              消息内容
     * @param unreadExcludeUserIds 未读计数排除用户 ID 列表
     * @return 新消息 ID
     */
    Long appendMessageAndSyncState(Long conversationId,
                                   Long senderId,
                                   String messageType,
                                   String content,
                                   String clientMessageId,
                                   Collection<Long> unreadExcludeUserIds);
}

