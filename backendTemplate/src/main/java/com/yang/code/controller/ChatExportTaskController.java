package com.yang.code.controller;

import com.yang.code.service.ChatExportTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 聊天导出任务控制器（空壳）。
 */
@RestController
@RequestMapping("/chat/export")
@RequiredArgsConstructor
public class ChatExportTaskController {

    private final ChatExportTaskService chatExportTaskService;
}
