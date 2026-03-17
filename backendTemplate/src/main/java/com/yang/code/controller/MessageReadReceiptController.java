package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.MessageReadAckDTO;
import com.yang.code.domain.vo.MessageReadUserVO;
import com.yang.code.service.MessageReadReceiptService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 消息已读回执控制器。
 */
@RestController
@RequestMapping("/chat/read-receipt")
@RequiredArgsConstructor
public class MessageReadReceiptController {

    private final MessageReadReceiptService messageReadReceiptService;

    /**
     * 写入当前用户对某条消息的已读回执。
     *
     * @param dto 会话ID + 消息ID
     * @return 无返回体
     */
    @PostMapping("/ack")
    public Result<Void> ackRead(@Valid @RequestBody MessageReadAckDTO dto) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        messageReadReceiptService.ackRead(currentUserId, dto.getConversationId(), dto.getMessageId());
        return Result.success();
    }

    /**
     * 查询某条消息的已读人数。
     *
     * @param messageId 消息ID
     * @return 已读人数
     */
    @GetMapping("/count")
    public Result<Long> count(@RequestParam Long messageId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(messageReadReceiptService.countReaders(currentUserId, messageId));
    }

    /**
     * 查询某条消息的已读用户列表。
     *
     * @param messageId 消息ID
     * @param size      返回条数，默认20
     * @return 已读用户列表
     */
    @GetMapping("/users")
    public Result<List<MessageReadUserVO>> users(@RequestParam Long messageId,
                                                 @RequestParam(defaultValue = "20") Integer size) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(messageReadReceiptService.listReaders(currentUserId, messageId, size));
    }

    /**
     * 查询单聊会话中“对方”已读到的消息ID。
     *
     * @param conversationId 会话ID（仅单聊有效）
     * @return 对方已读指针（群聊或暂无时可能为 null）
     */
    @GetMapping("/single/peer-last-read")
    public Result<Long> singlePeerLastRead(@RequestParam Long conversationId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(messageReadReceiptService.getSinglePeerLastReadMessageId(currentUserId, conversationId));
    }
}
