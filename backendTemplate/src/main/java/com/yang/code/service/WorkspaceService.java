package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.WorkspaceDTO;
import com.yang.code.domain.entity.Workspace;

import java.util.List;

/**
 * 专栏服务接口
 */
public interface WorkspaceService extends IService<Workspace> {

    /** 创建专栏 */
    Workspace create(WorkspaceDTO dto);

    /** 更新专栏信息 */
    void update(Workspace workspace);

    /** 删除专栏（逻辑删除） */
    void delete(Long id);

    /** 根据ID查专栏 */
    Workspace getById(Long id);

    /** 自己查询自己：查询某用户的所有专栏 */
    List<Workspace> listByUserId(Long userId);

    /** 专栏文章数 +1（发布文章时调用） */
    boolean incrementArticleCount(Long workspaceId);

    /** 专栏文章数 -1（删除/移出文章时调用） */
    boolean decrementArticleCount(Long workspaceId);
}
