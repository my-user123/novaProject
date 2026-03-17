package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.ArticleTag;

import java.util.List;

/**
 * 文章-标签关联服务接口
 *
 * @author yang
 */
public interface ArticleTagService extends IService<ArticleTag> {

    /** 查询某文章的所有标签 ID */
    List<Long> listTagIdsByArticleId(Long articleId);

    /**
     * 给文章设置新标签（先删后插）
     * 
     * @param articleId 文章的id
     * @param tagIds    文章新添加的标签的id 这里纯入的是标签的id 说明这些标签已经被加入到Tag表里面了
     */
    void updatePublish(Long articleId, List<Long> tagIds);

    /**
     * 新文章发布，将文章id和对应使用的标签记录 插入到表中
     * 潜在的前提：tagIds中的标签 真的已经在tag表中真实存在
     */
    void newPublish(Long articleId, List<Long> tagIds);

    /** 删除文章的所有旧的标签关联 */
    void deleteByArticleId(Long articleId);
}
