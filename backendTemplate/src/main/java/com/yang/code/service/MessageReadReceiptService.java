package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.vo.MessageReadUserVO;
import com.yang.code.domain.entity.MessageReadReceipt;

import java.util.List;

public interface MessageReadReceiptService extends IService<MessageReadReceipt> {

    /**
     * 写入当前用户对指定消息的已读回执（幂等）。
     *
     * @param currentUserId   当前用户ID
     * @param conversationId  会话ID
     * @param messageId       消息ID
     */
    void ackRead(Long currentUserId, Long conversationId, Long messageId);

    /**
     * 查询指定消息的已读人数。
     *
     * @param currentUserId 当前用户ID
     * @param messageId     消息ID
     * @return 已读人数
     */
    Long countReaders(Long currentUserId, Long messageId);

    /**
     * 查询指定消息的已读用户列表。
     *
     * @param currentUserId 当前用户ID
     * @param messageId     消息ID
     * @param size          返回条数
     * @return 已读用户列表
     */
    List<MessageReadUserVO> listReaders(Long currentUserId, Long messageId, Integer size);

    /**
     * 查询单聊会话中“对方”的已读指针（last_read_message_id）。
     * <p>
     * 仅用于单聊 UI 显示“已读”标记；群聊返回 null。
     * </p>
     *
     * @param currentUserId 当前用户ID
     * @param conversationId 会话ID
     * @return 对方已读到的消息ID（可能为 null）
     */
    Long getSinglePeerLastReadMessageId(Long currentUserId, Long conversationId);
}
