package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.SendChatMessageDTO;
import com.yang.code.domain.vo.MessageVO;
import com.yang.code.domain.vo.MessagePageVO;
import com.yang.code.service.ChatMessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 聊天消息控制器。
 */
@RestController
@RequestMapping("/chat/message")
@RequiredArgsConstructor
public class ChatMessageController {

    private final ChatMessageService chatMessageService;


    /**
     * 拉取会话消息流（分页）。
     * <p>
     * cursorId 为空表示首屏；有值表示继续上拉历史消息。
     * </p>
     */
    @GetMapping("/list")
    public Result<MessagePageVO> list(@RequestParam Long conversationId,
                                      @RequestParam(required = false) Long cursorId,
                                      @RequestParam(defaultValue = "20") Integer size) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(chatMessageService.listMessages(currentUserId, conversationId, cursorId, size));
    }

    @PostMapping("/send")
    public Result<MessageVO> send(@Valid @RequestBody SendChatMessageDTO dto) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(chatMessageService.sendMessage(currentUserId, dto));
    }

    /**
     * 导出会话聊天记录为 TXT 文件。
     *
     * @param conversationId 会话ID
     */
    @GetMapping("/export/txt")
    public void exportTxt(@RequestParam Long conversationId, HttpServletResponse response) throws IOException {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        byte[] txtBytes = chatMessageService.exportConversationTxt(currentUserId, conversationId);

        // 文件名带上会话ID与导出时间，便于用户区分多次导出文件。
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String fileName = "conversation_" + conversationId + "_" + timestamp + ".txt";
        String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");

        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/plain;charset=UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''" + encodedFileName);
        response.setContentLength(txtBytes.length);
        response.getOutputStream().write(txtBytes);
        response.flushBuffer();
    }
}
