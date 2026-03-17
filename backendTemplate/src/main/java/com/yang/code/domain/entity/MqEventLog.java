package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * MQ 消费幂等日志
 * 每个 eventId 仅允许成功插入一次，用于防止重复消费。
 *
 * @author yang
 */
@Data
@TableName("mq_event_log")
public class MqEventLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 事件唯一ID
     */
    private String eventId;

    /**
     * 事件类型，例如 LIKE、COLLECT
     */
    private String eventType;

    private LocalDateTime createTime;
}
