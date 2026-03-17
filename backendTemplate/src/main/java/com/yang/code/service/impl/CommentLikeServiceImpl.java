package com.yang.code.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.domain.entity.CommentLike;
import com.yang.code.mapper.CommentLikeMapper;
import com.yang.code.service.CommentLikeService;
import org.springframework.stereotype.Service;

@Service
public class CommentLikeServiceImpl extends ServiceImpl<CommentLikeMapper, CommentLike> implements CommentLikeService {

    // 具体业务逻辑写在这里
}