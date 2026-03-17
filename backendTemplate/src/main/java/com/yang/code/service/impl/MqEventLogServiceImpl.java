package com.yang.code.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.domain.entity.MqEventLog;
import com.yang.code.mapper.MqEventLogMapper;
import com.yang.code.service.MqEventLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * MQ 幂等日志服务实现
 *
 * @author yang
 */
@Slf4j
@Service
public class MqEventLogServiceImpl extends ServiceImpl<MqEventLogMapper, MqEventLog>
        implements MqEventLogService {

    @Override
    public boolean tryMarkProcessed(String eventId, String eventType) {
        MqEventLog logRecord = new MqEventLog();
        logRecord.setEventId(eventId);
        logRecord.setEventType(eventType);
        try {
            return this.save(logRecord);
        } catch (DuplicateKeyException e) {
            log.info("[MqEventLog] 重复事件，忽略 eventId={}, eventType={}", eventId, eventType);
            return false;
        }
    }
}
