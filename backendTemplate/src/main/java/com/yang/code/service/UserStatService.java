package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.UserStat;

import java.util.Optional;

/**
 * 用户统计服务接口
 *
 * @author yang
 */
public interface UserStatService extends IService<UserStat> {


    /** 初始化统计行（注册时调用） */
    void init(Long userId);

    /** 粉丝数 +1 / -1 */
    void incrFollower(Long userId, int delta);

    /** 关注数 +1 / -1 */
    void incrFollowing(Long userId, int delta);

    /** 文章数 +1 / -1 */
    void incrArticle(Long userId, int delta);

    /**
     * 缓存懒加载 确保 Redis 中有数据，没有则从 DB 加载
     * @param userId 用户id
     */
    Optional<UserStat> ensureUserStatsInRedis(Long userId);

}
