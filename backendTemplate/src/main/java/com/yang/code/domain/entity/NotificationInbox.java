package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 通知收件箱实体（离线可见）。
 */

/**
 * 通知收件箱实体类
 * 对应数据库表：notification_inbox
 * 核心逻辑：记录“谁(actorId)”对“你的什么东西(bizId)”做了“什么动作(type)”，并通知“你(userId)”
 */
@Data
@TableName("notification_inbox")
public class NotificationInbox implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 通知接收人ID (To: 发给谁，这条通知属于谁的收件箱)
     */
    private Long userId;

    /**
     * 动作触发人ID (From: 谁干的。比如谁点的赞。如果是系统自动发的通知，可为 null 或 0)
     */
    private Long actorId;

    /**
     * 触发人名称快照 (冗余字段。为了让通知列表直接展示“张三赞了你”，避免再去高频连表查询 User 表)
     */
    private String actorName;

    /**
     * 通知类型 (枚举或约定的字符串。例如：image_like 图片点赞, image_comment 图片评论, sys_notice 系统通知)
     */
    private String type;

    /**
     * 业务ID (关联的目标ID。比如被点赞的图片ID、被回复的评论ID。前端拿到它就能实现点击通知跳转到对应详情页)
     */
    private Long bizId;

    /**
     * 通知标题 (例如："收到新点赞"、"系统审核结果")
     */
    private String title;

    /**
     * 通知内容 (例如："觉得你的作品很赞！"、"您的图片因违规已被下架")
     */
    private String content;

    /**
     * 阅读状态 (0-未读, 1-已读)
     */
    private Integer isRead;

    /**
     * 已读时间 (用户点击查看该条通知的精确时间)
     */
    private LocalDateTime readTime;

    /**
     * 创建时间 (通知产生/入库的时间)
     */
    private LocalDateTime createTime;
}
