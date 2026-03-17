package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.MqEventLog;

/**
 * MQ 幂等日志服务
 *
 * @author yang
 */
public interface MqEventLogService extends IService<MqEventLog> {

    /**
     * 尝试标记事件已处理
     *
     * @return true=首次处理，false=重复事件
     */
    boolean tryMarkProcessed(String eventId, String eventType);
}
