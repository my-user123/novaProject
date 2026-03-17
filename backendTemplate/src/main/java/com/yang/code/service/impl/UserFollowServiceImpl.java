package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.entity.UserFollow;
import com.yang.code.domain.entity.UserStat;
import com.yang.code.domain.vo.MyMutualFollowVO;
import com.yang.code.mapper.UserFollowMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.service.UserFollowService;
import com.yang.code.service.UserStatService;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.yang.code.common.utils.RedisTypeUtils.toLong;

/**
 * 用户关注服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class UserFollowServiceImpl extends ServiceImpl<UserFollowMapper, UserFollow> implements UserFollowService {
    private final RedisTemplate<String, Object> redisTemplate;
    private final UserStatService userStatService;
    private final UserMapper userMapper;


    /**
     * 查出当前数据库中 有没有这两个人的记录 (被逻辑删除和没有被逻辑删除的都算)
     * * @param fromUserId 发起方ID
     *
     * @param toUserId 接收方/目标方ID
     * @return null (无记录) / 0 (正常) / 1 (已逻辑删除)
     */
    private Integer getRelationStatus(Long fromUserId, Long toUserId) {
        // 如果数据库中有记录，mapper 会返回 deleted字段的值；
        // 如果没有记录，会返回 null
        return this.getBaseMapper().getRelationStatus(fromUserId, toUserId);
    }

    // 返回fromUserId  有没有 关注  toUserId
    @Override
    public boolean checkIsFollowed(Long fromUserId, Long toUserId) {
        Integer status = getRelationStatus(fromUserId, toUserId);
        return status != null && status == 0;
    }

    @Override
    public List<MyMutualFollowVO> findMyMutualFollowers() {
        Long currentUserId = SecurityUtils.getCurrentUserIdSafely();

        // ── 先查缓存/统计表，互关数为0直接返回，避免无效查库 ──────────────
        String redisKey = RedisKeyConstants.userStats(currentUserId);
        if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
            Object o = redisTemplate.opsForHash().get(redisKey, "mutual_follow_count");
            if (toLong(o) == 0L) return List.of();
        } else {
            UserStat userStat = userStatService.getById(currentUserId);
            if (userStat == null) throw new CustomException(ResultCode.BAD_REQUEST);
            if (userStat.getMutualFollowCount() == 0L) return List.of();
        }

        // ── 查我的粉丝（followeeId = 我）────────────────────────────────
        Set<Long> fansIdSet = this.list(
                        new LambdaQueryWrapper<UserFollow>()
                                .eq(UserFollow::getFolloweeId, currentUserId))
                .stream()
                .map(UserFollow::getFollowerId)
                .collect(Collectors.toSet());

        if (fansIdSet.isEmpty()) return List.of();

        // ── 查我关注的人（followerId = 我）──────────────────────────────
        Set<Long> followingIdSet = this.list(
                        new LambdaQueryWrapper<UserFollow>()
                                .eq(UserFollow::getFollowerId, currentUserId))
                .stream()
                .map(UserFollow::getFolloweeId)
                .collect(Collectors.toSet());

        if (followingIdSet.isEmpty()) return List.of();

        // ── 求交集：既是粉丝，又是我关注的人 = 互关 ─────────────────────
        fansIdSet.retainAll(followingIdSet);
        if (fansIdSet.isEmpty()) return List.of();

        // ── 批量查互关用户的资料 ─────────────────────────────────────────
        List<User> mutualFollowUsers = userMapper.selectList(
                new LambdaQueryWrapper<User>().in(User::getId, fansIdSet));

        // ── 组装 VO ──────────────────────────────────────────────────────
        return mutualFollowUsers.stream().map(user -> {
            // 对于 mutualFollowUsers 里面的每一个user  拿到 然后最后 return 了一个 vo
            MyMutualFollowVO vo = new MyMutualFollowVO();
            vo.setUserId(user.getId());
            vo.setUserName(user.getUsername());
            vo.setUserAvatar(user.getAvatar());
            return vo;
            // 返回  // List<MyMutualFollowVO>
        }).toList();
    }


    @SuppressWarnings(value = "all")
    private void updateUserStatsInRedis(Long fromUserId, Long toUserId, Long delta, boolean result) {
        boolean fromExists = Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.userStats(fromUserId)));
        boolean toExists = Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.userStats(toUserId)));
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(@NonNull RedisOperations operations) {
                operations.opsForSet().add(
                        RedisKeyConstants.USER_DIRTY_SET,
                        String.valueOf(fromUserId),
                        String.valueOf(toUserId));
                operations.opsForHash().increment(RedisKeyConstants.userDelta(fromUserId), "following_count", delta);
                operations.opsForHash().increment(RedisKeyConstants.userDelta(toUserId), "fans_count", delta);
                if (fromExists) {
                    operations.opsForHash().increment(RedisKeyConstants.userStats(fromUserId), "following_count", delta);
                }
                if (toExists) {
                    operations.opsForHash().increment(RedisKeyConstants.userStats(toUserId), "fans_count", delta);
                }
                if (result) {
                    operations.opsForHash().increment(RedisKeyConstants.userDelta(fromUserId), "mutual_follow_count", delta);
                    operations.opsForHash().increment(RedisKeyConstants.userDelta(toUserId), "mutual_follow_count", delta);
                    if (fromExists) {
                        operations.opsForHash().increment(RedisKeyConstants.userStats(fromUserId), "mutual_follow_count", delta);
                    }
                    if (toExists) {
                        operations.opsForHash().increment(RedisKeyConstants.userStats(toUserId), "mutual_follow_count", delta);
                    }
                }
                return null;
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void follow(Long fromUserId, Long toUserId) {
        Integer status = getRelationStatus(fromUserId, toUserId);
        if (status != null && status == 0) {
            throw new CustomException("已经关注过了");
        }
        if (status == null) {
            // 根本不存在  直接插入
            UserFollow userFollow = new UserFollow();
            userFollow.setFollowerId(fromUserId);
            userFollow.setFolloweeId(toUserId);
            this.save(userFollow);
        } else if (status == 1) {
            // 曾经加过但删除了 -> 走 Update 恢复逻辑
            int rows = this.getBaseMapper().restoreDeletedRelation(fromUserId, toUserId);
            if (rows == 0) {
                throw new CustomException("服务繁忙，请稍后重试");
            }
        }
        //到这里 fromUserId  就真的 关注了 toUserId
        boolean result = checkIsFollowed(toUserId, fromUserId);
        updateUserStatsInRedis(fromUserId, toUserId, 1L, result);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unfollow(Long fromUserId, Long toUserId) {
        Integer status = getRelationStatus(fromUserId, toUserId);
        if (status == null || status == 1) {
            return;
        }

        // status == 0  记录存在 且没有被逻辑删除 则 逻辑删除
        boolean remove = remove(new LambdaQueryWrapper<UserFollow>()
                .eq(UserFollow::getFollowerId, fromUserId)
                .eq(UserFollow::getFolloweeId, toUserId));
        if (!remove) {
            throw new CustomException("服务繁忙，请稍后重试");
        }
        boolean result = checkIsFollowed(toUserId, fromUserId);
        updateUserStatsInRedis(fromUserId, toUserId, -1L, result);
    }
}
