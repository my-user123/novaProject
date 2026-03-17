package com.yang.code.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yang.code.domain.entity.UserStat;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserStatMapper extends BaseMapper<UserStat> {
}
