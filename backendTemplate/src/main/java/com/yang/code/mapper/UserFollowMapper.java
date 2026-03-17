package com.yang.code.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yang.code.domain.entity.UserFollow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserFollowMapper extends BaseMapper<UserFollow> {


    @Select("select deleted from user_follow where follower_id=#{fromUserId} and followee_id=#{toUserId} LIMIT 1")
    Integer getRelationStatus(@Param("fromUserId") Long fromUserId,
                              @Param("toUserId") Long toUserId);

    @Update("update user_follow set deleted=0 where follower_id=#{fromUserId} and followee_id=#{toUserId}")
    int restoreDeletedRelation(@Param("fromUserId") Long fromUserId,
                               @Param("toUserId") Long toUserId);
}
