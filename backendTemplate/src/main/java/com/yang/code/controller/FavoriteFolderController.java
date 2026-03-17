package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.FavoriteFolderCreateDTO;
import com.yang.code.domain.vo.FavoriteFolderVO;
import com.yang.code.service.FavoriteFolderService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 收藏夹相关接口
 */
@RestController
@RequestMapping("/favorite/folder")
public class FavoriteFolderController {

    @Resource
    private FavoriteFolderService favoriteFolderService;

    /**
     * 获取当前用户的所有收藏夹
     * 场景： 自己查看自己主页的时候 或者收藏某一篇文章的时候
     */
    @GetMapping("/list")
    public Result<List<FavoriteFolderVO>> list() {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        List<FavoriteFolderVO> favoriteFolderVOS = favoriteFolderService.
                listByUserId(currentUserId);
        return Result.success(favoriteFolderVOS);
    }

    @PostMapping
    public Result<FavoriteFolderVO> create(@Valid @RequestBody FavoriteFolderCreateDTO dto) {
        FavoriteFolderVO favoriteFolderVO = favoriteFolderService.create(dto);
        return Result.success(favoriteFolderVO);
    }

}
