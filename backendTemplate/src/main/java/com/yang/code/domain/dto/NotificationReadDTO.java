package com.yang.code.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * 通知已读请求。
 */
@Data
public class NotificationReadDTO {

    /**
     * true 表示全部已读。
     */
    private Boolean readAll;

    /**
     * readAll=false 时，按 id 列表标记已读。
     */
    private List<Long> notificationIds;
}
