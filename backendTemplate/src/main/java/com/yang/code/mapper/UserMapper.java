package com.yang.code.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yang.code.domain.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper

public interface UserMapper extends BaseMapper<User> {
    @Select("SELECT * FROM user WHERE email = #{email} AND deleted = 0 LIMIT 1")
    User selectByEmail(@Param("email") String email);
}
