package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.FavoriteFolderCreateDTO;
import com.yang.code.domain.entity.FavoriteFolder;
import com.yang.code.domain.vo.FavoriteFolderVO;

import java.util.List;

/**
 * 收藏夹服务接口
 *
 * @author yang
 */
public interface FavoriteFolderService extends IService<FavoriteFolder> {

    List<FavoriteFolderVO> listByUserId(Long userId);

    FavoriteFolderVO create(FavoriteFolderCreateDTO dto);

    void update(FavoriteFolder folder);

    void delete(Long folderId, Long operatorId);

    void updateNumber(Long folderId, Long delta);
}
