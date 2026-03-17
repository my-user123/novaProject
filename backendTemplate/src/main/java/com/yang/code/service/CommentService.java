package com.yang.code.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.CommentCursorSearchDTO;
import com.yang.code.domain.dto.CommentLikeDTO;
import com.yang.code.domain.dto.CommentPublishDTO;
import com.yang.code.domain.dto.SubCommentQueryDTO;
import com.yang.code.domain.entity.Comment;
import com.yang.code.domain.vo.CommentCursorPageVO;
import com.yang.code.domain.vo.CommentFeedVO;
import com.yang.code.domain.vo.SubCommentVO;

public interface CommentService extends IService<Comment> {


    CommentCursorPageVO searchComment(CommentCursorSearchDTO dto);

    boolean toggleLike(Long currentUserId, CommentLikeDTO commentLikeDTO);

    CommentFeedVO publishComment(Long currentUserId, CommentPublishDTO commentPublishDTO);

    Page<SubCommentVO> getSubComments(SubCommentQueryDTO dto);

    void deleteComment(Long currentUserId, Long commentId);
}
