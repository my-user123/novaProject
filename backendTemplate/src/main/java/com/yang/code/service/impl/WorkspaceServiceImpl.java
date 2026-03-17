package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.WorkspaceDTO;
import com.yang.code.domain.entity.Workspace;
import com.yang.code.mapper.WorkspaceMapper;
import com.yang.code.service.WorkspaceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 专栏服务实现类
 */
@Slf4j
@Service
public class WorkspaceServiceImpl extends ServiceImpl<WorkspaceMapper, Workspace> implements WorkspaceService {

    // ServiceImpl 已经注入了 baseMapper（即 WorkspaceMapper），无需再手动声明

    @Override
    public Workspace create(WorkspaceDTO dto) {
        String name = dto.getName();
        String description = dto.getDescription();
        String coverUrl = dto.getCoverUrl();
        Integer isPublic = dto.getIsPublic();
        Workspace workspace = new Workspace();
        workspace.setUserId(SecurityUtils.getCurrentUserId());
        workspace.setName(name);
        workspace.setDescription(description);
        workspace.setCoverUrl(StringUtils.hasText(coverUrl) ? coverUrl : "");
        workspace.setArticleCount(0);
        workspace.setIsPublic(isPublic);
        this.save(workspace); // ServiceImpl.save() = insert
        log.info("专栏创建成功: userId={}, name={}", workspace.getUserId(), workspace.getName());
        return workspace;
    }

    @Override
    public void update(Workspace workspace) {
        /*
         * MyBatis-Plus updateById 默认更新机制 (FieldStrategy.NOT_NULL)：
         * 1. 查询条件：自动提取实体中的主键（Id）作为 WHERE 条件。
         * 2. 动态更新：仅将实体中“非 null”的字段拼接进 UPDATE SET 语句中。
         * （注：为 null 的字段会被直接忽略，不会将数据库原有值覆盖为 null）
         */
        updateById(workspace);
    }

    @Override
    public void delete(Long id) {
        removeById(id); // ServiceImpl.removeById() = 逻辑删除
    }

    @Override
    public Workspace getById(Long id) {
        Workspace workspace = super.getById(id); // ServiceImpl.getById()
        if (workspace == null) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "专栏不存在");
        }
        return workspace;
    }

    @Override
    public List<Workspace> listByUserId(Long userId) {
        return list(new LambdaQueryWrapper<Workspace>()
                .eq(Workspace::getUserId, userId)
                .orderByDesc(Workspace::getCreateTime)); // ServiceImpl.list()
    }

    @Override
    public boolean incrementArticleCount(Long workspaceId) {
        if (workspaceId == null){
            return false;
        }
        return update(new LambdaUpdateWrapper<Workspace>()
                .eq(Workspace::getId, workspaceId)
                .setSql("article_count = article_count + 1"));
    }

    @Override
    public boolean decrementArticleCount(Long workspaceId) {
        if (workspaceId == null)
            return false;
       return  update(new LambdaUpdateWrapper<Workspace>()
                .eq(Workspace::getId, workspaceId)
                .setSql("article_count = GREATEST(article_count - 1, 0)"));
    }
}
