package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.ArticleCursorSearchDTO;
import com.yang.code.domain.dto.ArticleDetailDTO;
import com.yang.code.domain.dto.ArticleDraftDTO;
import com.yang.code.domain.dto.ArticlePublishDTO;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.vo.ArticleCursorPageVO;
import com.yang.code.domain.vo.ArticleDetailVO;

public interface ArticleService extends IService<Article> {

    Long publish(ArticlePublishDTO dto);

    /**
     * 存草稿（所有字段均可选）
     */
    Long saveDraft(ArticleDraftDTO dto);

    void delete(Long articleId);

    ArticleCursorPageVO search(ArticleCursorSearchDTO articleCursorSearchDTO);

    ArticleDetailVO detail(ArticleDetailDTO articleDetailDTO);

    Integer resolveVisibilityConflict(Long workSpaceId, Integer articleVisibility);

    /**
     * 获取文章分享链接
     */
    String getShareUrl(Long articleId);

}
