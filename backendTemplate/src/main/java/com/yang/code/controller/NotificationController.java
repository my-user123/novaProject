package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.NotificationReadDTO;
import com.yang.code.domain.vo.NotificationPageVO;
import com.yang.code.service.NotificationInboxService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 通知相关接口（需登录）。
 * <p>
 * 设计目标：
 * 1. 提供通知列表查询（页面首屏拉取/下拉刷新）；
 * 2. 提供未读数查询（Header 红点）；
 * 3. 提供已读回写（单条或全部）。
 * </p>
 */
@RestController
@RequestMapping("/notification")
@RequiredArgsConstructor
@Validated
public class NotificationController {

    private final NotificationInboxService notificationInboxService;

    /**
     * 分页查询当前登录用户的通知列表。
     *
     * @param pageNum    页码（从1开始）
     * @param pageSize   每页条数（最大50）
     * @param unreadOnly true=仅未读，false=全部
     * @return 通知分页数据
     */
    @GetMapping("/list")
    public Result<NotificationPageVO> list(@RequestParam(defaultValue = "1") @Min(1) Integer pageNum,
                                           @RequestParam(defaultValue = "10") @Min(1) @Max(50) Integer pageSize,
                                           @RequestParam(defaultValue = "false") Boolean unreadOnly) {
        Long userId = SecurityUtils.getCurrentUserId();
        NotificationPageVO result = notificationInboxService.
                pageMyNotifications(userId, pageNum, pageSize, unreadOnly);
        return Result.success(result);
    }

    /**
     * 查询当前登录用户未读通知总数。
     *
     * 典型用途：Header 全局红点展示。
     */
    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(notificationInboxService.countUnread(userId));
    }

    /**
     * 标记通知已读。
     *
     * 支持两种模式：
     * 1. readAll=true：全部已读；
     * 2. readAll=false 且携带 notificationIds：按ID批量已读。
     */
    @PostMapping("/read")
    public Result<Void> read(@RequestBody NotificationReadDTO dto) {
        Long userId = SecurityUtils.getCurrentUserId();
        notificationInboxService.markRead(userId, dto);
        return Result.success();
    }
}
