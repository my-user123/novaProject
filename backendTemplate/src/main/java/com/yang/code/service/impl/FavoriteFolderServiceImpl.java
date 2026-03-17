package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.FavoriteFolderCreateDTO;
import com.yang.code.domain.entity.FavoriteFolder;
import com.yang.code.domain.vo.FavoriteFolderVO;
import com.yang.code.mapper.FavoriteFolderMapper;
import com.yang.code.mapper.FavoriteItemMapper;
import com.yang.code.service.FavoriteFolderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 收藏夹服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class FavoriteFolderServiceImpl extends ServiceImpl<FavoriteFolderMapper, FavoriteFolder>
        implements FavoriteFolderService {

    private final FavoriteItemMapper favoriteItemMapper;

    @Override
    public List<FavoriteFolderVO> listByUserId(Long userId) {
        List<FavoriteFolder> favoriteFolders = this.getBaseMapper().
                selectList(new LambdaQueryWrapper<FavoriteFolder>()
                        .eq(FavoriteFolder::getUserId, userId));
        //遍历 然后组装 返回
        List<FavoriteFolderVO> returnList = new ArrayList<>();
        for (int i = 0; i < favoriteFolders.size(); i++) {
            FavoriteFolderVO favoriteFolderVO = new FavoriteFolderVO();
            BeanUtils.copyProperties(favoriteFolders.get(i), favoriteFolderVO);
            returnList.add(favoriteFolderVO);
        }
        return returnList;
    }

    @Override
    public FavoriteFolderVO create(FavoriteFolderCreateDTO dto) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        // 对名称做 trim，避免“前后空格不同但本质同名”的收藏夹被重复创建。
        String folderName = dto.getName() == null ? "" : dto.getName().trim();
        if (folderName.isEmpty()) {
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "收藏夹名称不能为空");
        }

        // 同一用户下不允许出现重名收藏夹（忽略首尾空格差异）。
        Long duplicateCount = this.count(new LambdaQueryWrapper<FavoriteFolder>()
                .eq(FavoriteFolder::getUserId, currentUserId)
                .eq(FavoriteFolder::getName, folderName));
        if (duplicateCount != null && duplicateCount > 0) {
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "收藏夹名称已存在，请更换名称");
        }

        FavoriteFolder folder = new FavoriteFolder();
        folder.setUserId(currentUserId);
        folder.setName(folderName);
        folder.setDescription(dto.getDescription());
        folder.setIsPublic(dto.getIsPublic());
        folder.setArticleCount(0);
        this.getBaseMapper().insert(folder);
        // 主键回显
        Long newFolderId = folder.getId();
        FavoriteFolderVO vo = new FavoriteFolderVO();
        vo.setId(newFolderId);
        vo.setUserId(currentUserId);
        vo.setName(folderName);
        vo.setDescription(dto.getDescription());
        vo.setIsPublic(dto.getIsPublic());
        vo.setArticleCount(0);
        return vo;
    }

    @Override
    public void update(FavoriteFolder folder) {
        this.getBaseMapper().updateById(folder);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long folderId, Long operatorId) {
        // TODO 1: 校验 operatorId 是否为收藏夹的归属用户
        // 先删所有明细，再删收藏夹
        favoriteItemMapper.delete(new LambdaQueryWrapper<com.yang.code.domain.entity.FavoriteItem>()
                .eq(com.yang.code.domain.entity.FavoriteItem::getFolderId, folderId));
        this.getBaseMapper().deleteById(folderId);
    }

    @Override
    public void updateNumber(Long folderId, Long delta) {
        if (folderId == null || delta == null || delta == 0L) {
            return;
        }
        // 使用 LambdaUpdateWrapper 实现底层 SQL 的原子加减
        this.update(new LambdaUpdateWrapper<FavoriteFolder>()
                .eq(FavoriteFolder::getId, folderId)
                .setSql("article_count = article_count + " + delta));
    }
}
