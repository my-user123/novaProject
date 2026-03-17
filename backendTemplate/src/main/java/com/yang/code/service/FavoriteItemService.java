package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.ArticleCollectDTO;
import com.yang.code.domain.entity.FavoriteItem;
import com.yang.code.domain.vo.ProfileSimpleArticleVO;

import java.util.List;

/**
 * 收藏明细服务接口
 *
 * @author yang
 */
public interface FavoriteItemService extends IService<FavoriteItem> {


    /**
     * 是否已收藏（任意收藏夹中）
     */
    boolean isCollected(Long articleId, Long userId);

    boolean toggleCollect(ArticleCollectDTO dto);

    void assignToFolder(Long articleId, Long currentUserId, Long folderId);

    /**
     * 查询当前用户某个收藏夹下的文章列表。
     *
     * @param currentUserId 当前用户ID
     * @param folderId      收藏夹ID
     * @return 收藏夹文章列表
     */
    List<ProfileSimpleArticleVO> listMyFolderArticles(Long currentUserId, Long folderId);
}
