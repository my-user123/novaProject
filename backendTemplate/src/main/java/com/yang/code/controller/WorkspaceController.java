package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.WorkspaceDTO;
import com.yang.code.domain.entity.Workspace;
import com.yang.code.service.WorkspaceService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 专栏相关接口
 * GET /workspace/my → 查询我的专栏列表（需登录）
 * POST /workspace → 创建专栏（需登录）
 * PUT /workspace/{id} → 更新专栏信息（需登录，只能改自己的）
 * DELETE /workspace/{id} → 删除专栏（需登录，只能删自己的）
 */
@RestController
@RequestMapping("/workspace")
public class WorkspaceController {

    @Resource
    private WorkspaceService workspaceService;

    /** 自己查看自己的专栏：查询当前用户的专栏列表 */
    @GetMapping("/my")
    public Result<List<Workspace>> myWorkspaces() {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(workspaceService.listByUserId(userId));
    }

    /** 用户在浏览的时候查询别人:查询某用户的公开专栏（公开接口，不需要登录） */
    @GetMapping("/user/{userId}")
    public Result<List<Workspace>> userWorkspaces(@PathVariable Long userId) {
        List<Workspace> list = workspaceService.listByUserId(userId)
                .stream()
                // 只返回公开的
                .filter(w -> w.getIsPublic() == 1)
                .toList();
        return Result.success(list);
    }

    /** 创建专栏  需要登录的状态下进行创建 */
    @PostMapping
    public Result<Workspace> create(@Valid @RequestBody WorkspaceDTO dto) {
        SecurityUtils.getCurrentUserId();
        Workspace workspace = workspaceService.create(dto);
        return Result.success(workspace);

    }

    /** 更新专栏信息（只能改自己的） */
    @PutMapping("/{id}")
    public Result<?> update(@PathVariable(value = "id") Long id, @RequestBody WorkspaceDTO dto) {
        Long userId = SecurityUtils.getCurrentUserId();
        Workspace workspace = workspaceService.getById(id);
        if (!workspace.getUserId().equals(userId)) {
            return Result.fail("无权修改他人的专栏");
        }
        // 2. 构建只包含"被修改字段"的实体
        Workspace updateWorkspace = new Workspace();
        updateWorkspace.setId(id); // 必须设置主键！

        // StringUtils.hasText 既防 null，又防空字符串 ""，非常严谨
        if(StringUtils.hasText(dto.getName())) {
            updateWorkspace.setName(dto.getName());
        }
        if(StringUtils.hasText(dto.getDescription())) {
            updateWorkspace.setDescription(dto.getDescription());
        }
        if(StringUtils.hasText(dto.getCoverUrl())) {
            updateWorkspace.setCoverUrl(dto.getCoverUrl());
        }
        updateWorkspace.setIsPublic(dto.getIsPublic());
        workspaceService.update(updateWorkspace);
        return Result.success();
    }

    /** 删除专栏（只能删自己的） 且是登录状态下 */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable(value = "id") Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        Workspace workspace = workspaceService.getById(id);
        if (!workspace.getUserId().equals(userId)) {
            return Result.fail("无权删除他人的专栏");
        }
        workspaceService.delete(id);
        return Result.success();
    }
}
