package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.vo.SingleChatRuleStatusVO;
import com.yang.code.service.SingleChatRuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 单聊规则控制器（空壳）。
 */
@RestController
@RequestMapping("/chat/rule")
@RequiredArgsConstructor
public class SingleChatRuleController {

    private final SingleChatRuleService singleChatRuleService;

    /**
     * 查询当前用户与目标用户之间的私聊规则状态。
     *
     * @param targetUserId 目标用户ID
     * @return 规则状态（是否可发送、提示文案等）
     */
    @GetMapping("/single/status")
    public Result<SingleChatRuleStatusVO> singleStatus(@RequestParam Long targetUserId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(singleChatRuleService.getRuleStatus(currentUserId, targetUserId));
    }
}
