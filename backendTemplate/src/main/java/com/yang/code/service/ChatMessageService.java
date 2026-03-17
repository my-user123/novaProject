package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.SendChatMessageDTO;
import com.yang.code.domain.entity.ChatMessage;
import com.yang.code.domain.vo.MessageVO;
import com.yang.code.domain.vo.MessagePageVO;

public interface ChatMessageService extends IService<ChatMessage> {

	/**
	 * 分页查询会话消息。
	 *
	 * @param currentUserId 当前用户ID
	 * @param conversationId 会话ID
	 * @param cursorId 分页游标（为空表示首屏）
	 * @param size 页大小
	 * @return 分页数据（records + nextCursor + hasMore）
	 */
	MessagePageVO listMessages(Long currentUserId, Long conversationId, Long cursorId, Integer size);

	MessageVO sendMessage(Long currentUserId, SendChatMessageDTO dto);

	/**
	 * 导出会话聊天记录为 TXT 内容。
	 *
	 * @param currentUserId  当前登录用户ID
	 * @param conversationId 会话ID
	 * @return TXT 文件字节数组（UTF-8 编码）
	 */
	byte[] exportConversationTxt(Long currentUserId, Long conversationId);
}
