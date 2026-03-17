package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.ArticleLikeDTO;
import com.yang.code.domain.entity.ArticleLike;

/**
 * 文章点赞服务接口
 *
 * @author yang
 */
public interface ArticleLikeService extends IService<ArticleLike> {


    boolean isLiked(Long articleId, Long userId);

    boolean toggleLike(ArticleLikeDTO dto);
}
