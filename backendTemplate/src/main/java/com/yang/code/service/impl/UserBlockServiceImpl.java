package com.yang.code.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.domain.entity.UserBlock;
import com.yang.code.mapper.UserBlockMapper;
import com.yang.code.service.UserBlockService;
import com.yang.code.service.UserFollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户黑名单服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class UserBlockServiceImpl extends ServiceImpl<UserBlockMapper, UserBlock>
        implements UserBlockService {
    private final UserFollowService userFollowService;

    /**
     * 提供一个方法 检查现在user_block表里面 是否有这条记录的存在
     *
     * @param blockerId 拉黑者
     * @param blockedId 被拉黑者  （相当于 blockerId 拉黑 了 blockedId）
     */
    private Integer getRelationStatus(Long blockerId, Long blockedId) {
        // 如果数据库中有记录，mapper 会返回 deleted字段的值；
        // 如果没有记录，会返回 null
        return this.getBaseMapper().getRelationStatus(blockerId, blockedId);
    }

    @Override
    @Transactional
    public void block(Long blockerId, Long blockedId) {
        Integer status = getRelationStatus(blockerId, blockedId);
        if (status == null) {
            // 不存在记录 第一次拉黑 向表中插入记录
            //记得需要检查之前  blockerId  这个人有没有关注 blockedId
            // 直接无脑调用取关就行
            UserBlock userBlock = new UserBlock();
            userBlock.setBlockerId(blockerId);
            userBlock.setBlockedId(blockedId);
            save(userBlock);
        } else if (status == 1) {
            // 存在 但是被逻辑删除了 更新这个字段为0
            int rows = this.getBaseMapper().doBlockRelation(blockerId, blockedId);
            if (rows <= 0) {
                throw new CustomException("服务繁忙，请稍后重试");
            }
        }
        userFollowService.unfollow(blockerId, blockedId);
        // status=0  很好 符合现状
        //do nothing 所以就不写了
    }

    /**
     * 解除拉黑
     */
    @Override
    public void unblock(Long blockerId, Long blockedId) {
        Integer status = getRelationStatus(blockerId, blockedId);
        if (status == null) {
            return;
        } else if (status == 1) {
            // 已经被逻辑删除了（已经是未拉黑状态），直接返回
            return;
        } else {
            //status==0  更新逻辑删除字段为1
            int rows = this.getBaseMapper().unDoBlockRelation(blockerId, blockedId);
            if (rows <= 0) {
                throw new CustomException("服务繁忙，请稍后重试");
            }
        }
    }

    @Override
    public boolean checkIsBlocked(Long currentUserId, Long targetUserId) {
        Integer status = getRelationStatus(currentUserId, targetUserId);
        return status != null && status == 0;
    }
}
