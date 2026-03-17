package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.domain.entity.ArticleTag;
import com.yang.code.mapper.ArticleTagMapper;
import com.yang.code.service.ArticleTagService;
import com.yang.code.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文章-标签关联服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class ArticleTagServiceImpl extends ServiceImpl<ArticleTagMapper, ArticleTag> implements ArticleTagService {

    private final ArticleTagMapper articleTagMapper;
    private final TagService tagService;

    @Override
    public List<Long> listTagIdsByArticleId(Long articleId) {
        return articleTagMapper.selectList(new LambdaQueryWrapper<ArticleTag>()
                .eq(ArticleTag::getArticleId, articleId))
                .stream().map(ArticleTag::getTagId).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePublish(Long articleId, List<Long> tagIds) {
        // 1. 先彻底清理旧的标签关联记录 和 使用次数
        deleteByArticleId(articleId);
      //  tagService.updateCountList(tagsIdList,-1);
        // 2. 直接复用"新发布"的逻辑，一行代码搞定！
        newPublish(articleId, tagIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void newPublish(Long articleId, List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty())
            return;
        List<ArticleTag> list = tagIds.stream().map(tagId -> {
            ArticleTag at = new ArticleTag();
            at.setArticleId(articleId);
            at.setTagId(tagId);
            return at;
        }).toList();
        // 批量保存
        this.saveBatch(list);
    }

    @Override
    public void deleteByArticleId(Long articleId) {
        LambdaQueryWrapper<ArticleTag> eq = new LambdaQueryWrapper<ArticleTag>()
                .eq(ArticleTag::getArticleId, articleId);
        articleTagMapper.delete(eq);
    }
}
