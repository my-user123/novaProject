package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.UserFollow;
import com.yang.code.domain.vo.MyMutualFollowVO;

import java.util.List;

/**
 * 用户关注服务接口
 *
 * @author yang
 */
public interface UserFollowService extends IService<UserFollow> {

    /**
     * 动作：关注
     */
    void follow(Long followerId, Long followeeId);

    /**
     * 动作：取关
     */
    void unfollow(Long followerId, Long followeeId);

    /**
     * 查询 a  是否 关注了 b
     */
    boolean checkIsFollowed(Long fromUserId, Long toUserId);

    /**
     * 查询当前登录用户的互关好友
     */
    List<MyMutualFollowVO> findMyMutualFollowers();
}
