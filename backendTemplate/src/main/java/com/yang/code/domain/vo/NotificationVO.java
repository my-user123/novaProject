package com.yang.code.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知项返回对象（HTTP 列表接口使用）。
 * <p>
 * 说明：
 * 1. 该对象用于 /notification/list 返回；
 * 2. 与数据库实体 NotificationInbox 字段基本一一对应；
 * 3. 与 WebSocket 实时推送对象 WsNotificationPayload 不是同一个类型，职责不同。
 * </p>
 */
@Data
public class NotificationVO {

    /**
     * 通知主键ID（对应 notification_inbox.id）。
     *
     * 注意：
     * WsNotificationPayload.notificationId 与这里是同一个业务主键，
     * 只是命名不同（一个叫 id，一个叫 notificationId）。
     */
    private Long id;

    /** 通知类型，如 article_like */
    private String type;

    /** 触发人ID（谁做了这次动作） */
    private Long actorId;

    /** 触发人名称快照 */
    private String actorName;

    /** 业务ID（例如 articleId） */
    private Long bizId;

    /** 通知标题 */
    private String title;

    /** 通知正文 */
    private String content;

    /** 已读状态：0-未读，1-已读 */
    private Integer isRead;

    /** 通知创建时间 */
    private LocalDateTime createTime;
}
