package com.yang.code.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.CommentCursorSearchDTO;
import com.yang.code.domain.dto.CommentLikeDTO;
import com.yang.code.domain.dto.CommentPublishDTO;
import com.yang.code.domain.dto.SubCommentQueryDTO;
import com.yang.code.domain.vo.CommentCursorPageVO;
import com.yang.code.domain.vo.CommentFeedVO;
import com.yang.code.domain.vo.SubCommentVO;
import com.yang.code.service.CommentService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/comment")
/**
 * 和评论相关的controller
 */
public class CommentController {

    @Resource
    private CommentService commentService;

    /**
     * 获取评论列表 (统一入口)
     * 支持多种排序方式（按热度/按最新），具体分发逻辑在 Service 层实现。
     *
     * @param dto 评论分页搜索请求参数 (包含 articleId, size, 游标值, sortType等)
     * @return Result<CommentCursorPageVO> 统一封装的结果集，包含评论列表及下一页游标信息
     */
    @PostMapping("/list")
    public Result<CommentCursorPageVO> searchComment(@Valid @RequestBody CommentCursorSearchDTO dto) {
        CommentCursorPageVO result = commentService.searchComment(dto);
        return Result.success(result);
    }

    /**
     * 喜欢/取消喜欢某个评论
     * 采用 Toggle (切换) 模式：点一次喜欢，再点一次取消喜欢
     *
     * @return Result
     */
    @PostMapping("/like")
    public Result<Boolean> toggleLike(@Valid @RequestBody CommentLikeDTO commentLikeDTO) {
        // 获取当前登录用户ID
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean status = commentService.toggleLike(currentUserId, commentLikeDTO);
        return Result.success(status);
    }

    /**
     * 发表/回复评论 (合并为一个接口)
     *
     * @param commentPublishDTO 包含文章ID、内容、以及可选的 rootId 和 replyId
     * @return Result
     */
    @PostMapping("/publish")
    public Result<CommentFeedVO> publishComment(@Validated @RequestBody CommentPublishDTO commentPublishDTO) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        CommentFeedVO vo = commentService.publishComment(currentUserId, commentPublishDTO);
        return Result.success(vo);
    }

    /**
     * 4. 删除一个评论 (逻辑删除)
     *
     * @param commentId 准备删除的评论ID
     * @return Result
     */
    @DeleteMapping("/{commentId}")
    public Result<Void> deleteComment(@PathVariable("commentId") Long commentId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        commentService.deleteComment(currentUserId, commentId);
        return Result.success();
    }

    /**
     * 点击查看更多评论 (展开楼中楼) 必须登录 不在白名单里面
     * * @param dto 前端传来的分页和 rootId 参数
     *
     * @return 分页的子评论列表
     */
    @GetMapping("/sub")
    public Result<Page<SubCommentVO>> getMoreComments(@Validated SubCommentQueryDTO dto) {
        Page<SubCommentVO> resultPage = commentService.getSubComments(dto);
        return Result.success(resultPage);
    }

}