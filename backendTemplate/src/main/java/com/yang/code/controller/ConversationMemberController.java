package com.yang.code.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会话成员控制器。
 * <p>
 * 当前版本不再对外暴露 /conversation/member/read，
 * 统一使用 ConversationController 的 /conversation/{conversationId}/read 接口。
 * </p>
 */
@RestController
@RequestMapping("/conversation/member")
public class ConversationMemberController {
}
