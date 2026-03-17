package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.CommentStat;
import org.redisson.api.RLock;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 评论统计服务接口
 *
 * @author yang
 */
public interface CommentStatService extends IService<CommentStat> {

    /** 查询评论统计 */
    CommentStat getByCommentId(Long commentId);

    /** 初始化统计行（发表评论时调用） */
    void init(Long commentId);

    /** 点赞数 +1 / -1 */
    void incrLike(Long commentId, int delta);

}
