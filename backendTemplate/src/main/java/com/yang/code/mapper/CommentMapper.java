package com.yang.code.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yang.code.domain.entity.Comment;
import com.yang.code.domain.vo.CommentFeedVO;
import com.yang.code.domain.vo.SubCommentVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CommentMapper extends BaseMapper<Comment> {

    List<CommentFeedVO> searchComment(@Param("articleId") Long articleId,
                                      @Param("cursorScore") Double cursorScore,
                                      @Param("cursorCreateTime") LocalDateTime cursorCreateTime,
                                      @Param("size") Integer size);

    List<CommentFeedVO> searchLatest(@Param("articleId") Long articleId,
                                     @Param("cursorCreateTime") LocalDateTime cursorCreateTime,
                                     @Param("size") Integer size);

    Page<SubCommentVO> searchSubComments(Page<SubCommentVO> page,
                                         @Param("rootId") Long rootId);
}
