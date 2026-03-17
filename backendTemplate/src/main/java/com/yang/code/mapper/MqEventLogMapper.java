package com.yang.code.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yang.code.domain.entity.MqEventLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MqEventLogMapper extends BaseMapper<MqEventLog> {
}
