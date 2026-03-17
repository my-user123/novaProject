package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.domain.entity.CommentStat;
import com.yang.code.mapper.CommentStatMapper;
import com.yang.code.service.CommentStatService;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 评论统计服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class CommentStatServiceImpl extends ServiceImpl<CommentStatMapper, CommentStat>
        implements CommentStatService {

    private final CommentStatMapper commentStatMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public CommentStat getByCommentId(Long commentId) {
        return commentStatMapper.selectById(commentId);
    }

    @Override
    public void init(Long commentId) {
        CommentStat stat = new CommentStat();
        stat.setCommentId(commentId);
        commentStatMapper.insert(stat);
    }

    @Override
    public void incrLike(Long commentId, int delta) {
        commentStatMapper.update(null, new LambdaUpdateWrapper<CommentStat>()
                .eq(CommentStat::getCommentId, commentId)
                .setSql("like_count = like_count + " + delta));
    }

}
