package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.domain.dto.*;
import com.yang.code.domain.vo.ArticleCursorPageVO;
import com.yang.code.domain.vo.ArticleDetailVO;
import com.yang.code.service.ArticleLikeService;
import com.yang.code.service.ArticleService;
import com.yang.code.service.FavoriteItemService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * 文章相关接口
 * 公开接口：/article/list、/article/detail（在白名单中）
 * 需登录接口：发布、更新、删除、点赞、收藏、转发
 */
@RestController
@RequestMapping("/article")
public class ArticleController {

    @Resource
    private ArticleService articleService;

    @Resource
    private ArticleLikeService articleLikeService;

    @Resource
    private FavoriteItemService favoriteItemService;

    /**
     * 文章列表/搜索（公开）
     */
    @PostMapping("/list")
    public Result<?> search(@Valid @RequestBody ArticleCursorSearchDTO articleCursorSearchDTO) {
        ArticleCursorPageVO result = articleService.search(articleCursorSearchDTO);
        return Result.success(result);
    }

    /**
     * 文章详情（公开）
     */
    @PostMapping("/detail")
    public Result<?> detail(@Valid @RequestBody ArticleDetailDTO articleDetailDTO) {
        ArticleDetailVO articleDetail = articleService.detail(articleDetailDTO);
        return Result.success(articleDetail);
    }

    /**
     * 处理文章发布或更新时，专栏可见性与文章可见性冲突的统一入口
     */
    @PostMapping("/check-visibility")
    public Result<Integer> checkAndResolveVisibility(@RequestBody VisibilityCheckDTO dto) {
        Integer finalVisibility = articleService.resolveVisibilityConflict(
                dto.getWorkSpaceId(),
                dto.getArticleVisibility());
        // 返回最终安全、合法的可见性给前端
        return Result.success(finalVisibility);
    }

    /**
     * 发布文章（需登录）
     */
    @PostMapping
    public Result<Long> publish(@Valid @RequestBody ArticlePublishDTO dto) {
        Long articleId = articleService.publish(dto);
        return Result.success(articleId);
    }

    /**
     * 存草稿（需登录，所有字段均可选）
     */
    @PostMapping("/draft")
    public Result<Long> saveDraft(@RequestBody ArticleDraftDTO dto) {
        Long articleId = articleService.saveDraft(dto);
        return Result.success(articleId);
    }


    /**
     * 删除文章（需登录，只能删自己的文章）
     */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable(name = "id") Long articleId) {
        articleService.delete(articleId);
        return Result.success();
    }

    /**
     * 点赞 / 取消点赞（toggle）
     * <p>
     * 前端在 detail 接口拿到 isLiked 字段，知道当前状态
     * 用户点击按钮时直接告诉后端本次操作是点赞还是取消
     * action = 1：点赞 action = 0：取消点赞
     * <p>
     * 后端做幂等校验：重复点赞 / 重复取消，直接返回成功，不报错
     */
    @PostMapping("/like")
    public Result<?> toggleLike(@Valid @RequestBody ArticleLikeDTO dto) {
        boolean status = articleLikeService.toggleLike(dto);
        return Result.success(status);
    }

    /**
     * 收藏 / 取消收藏（toggle）
     * <p>
     * action = 1：收藏 action = 0：取消收藏
     * favoriteId：收藏夹 id（收藏时必传，取消时可不传）
     * <p>
     * 后端做幂等校验：重复收藏 / 重复取消，直接返回成功，不报错
     */
    @PostMapping("/collect")
    public Result<?> collect(@Valid @RequestBody ArticleCollectDTO dto) {
        boolean status = favoriteItemService.toggleCollect(dto);
        return Result.success(status);
    }

    /**
     * 获取分享链接
     */
    @GetMapping("/share/{id}")
    public Result<String> share(@PathVariable("id") Long id) {
        String url = articleService.getShareUrl(id);
        return Result.success(url);
    }
    
}
