package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.UserBlock;


/**
 * 用户黑名单服务接口
 *
 * @author yang
 */
public interface UserBlockService extends IService<UserBlock> {

    /**
     * 动作：拉黑用户
     */
    void block(Long blockerId, Long blockedId);

    /**
     * 动作：解除拉黑
     */
    void unblock(Long blockerId, Long blockedId);

    /**
     * 查询 a 是否 拉黑了 b
     *
     * @param currentUserId a
     * @param targetUserId  b
     * @return
     */
    boolean checkIsBlocked(Long currentUserId, Long targetUserId);
}
