package com.yang.code.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yang.code.domain.entity.UserBlock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserBlockMapper extends BaseMapper<UserBlock> {

    @Select("select deleted from user_block where blocker_id=#{blockerId} and blocked_id=#{blockedId} Limit 1")
    Integer getRelationStatus(
            @Param("blockerId") Long blockerId,
            @Param("blockedId") Long blockedId);


    @Update("update user_block set deleted=0 where blocker_id=#{blockerId} and blocked_id=#{blockedId}")
    int doBlockRelation(
            @Param("blockerId") Long blockerId,
            @Param("blockedId") Long blockedId
    );

    @Update("update user_block set deleted=1 where blocker_id=#{blockerId} and blocked_id=#{blockedId}")
    int unDoBlockRelation(
            @Param("blockerId") Long blockerId,
            @Param("blockedId") Long blockedId
    );

}
