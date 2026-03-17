package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.FavoriteAssignDTO;
import com.yang.code.domain.vo.ProfileSimpleArticleVO;
import com.yang.code.service.FavoriteItemService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@RestController
@RequestMapping("/favorite/item")
public class FavoriteItemController {

    @Resource
    private FavoriteItemService favoriteItemService;

    @PostMapping("/assign")
    public Result<Void> assignToFolder(@Valid @RequestBody FavoriteAssignDTO dto) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        favoriteItemService.assignToFolder(dto.getArticleId(), currentUserId, dto.getFolderId());
        return Result.success();
    }

    /**
     * 查询当前用户某个收藏夹下的文章列表。
     */
    @GetMapping("/folder/{folderId}/articles")
    public Result<List<ProfileSimpleArticleVO>> listFolderArticles(@PathVariable Long folderId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(favoriteItemService.listMyFolderArticles(currentUserId, folderId));
    }
}
