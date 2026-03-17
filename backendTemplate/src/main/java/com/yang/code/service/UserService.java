package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.MyProfileDTO;
import com.yang.code.domain.dto.UserProfileDTO;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.vo.DraftAndPrivateVO;
import com.yang.code.domain.vo.MyProfileVO;
import com.yang.code.domain.vo.UserProfileVO;

import java.util.Optional;

/**
 * 用户服务接口
 *
 * @author yang
 */
public interface UserService extends IService<User> {

    UserProfileVO profile(UserProfileDTO userProfileDTO);

    MyProfileVO myProfile(MyProfileDTO myProfileDTO);

    /**
     * 获取用户信息，优先查询 Redis，如果没有再通过双重检查锁查数据库
     */
    Optional<User> ensureUserInfoInRedis(Long userId);


    //查看自己的草稿箱
    DraftAndPrivateVO myDrafts(MyProfileDTO myProfileDTO);

    //查看自己的私密作品
    DraftAndPrivateVO myPrivates(MyProfileDTO myProfileDTO);

}
