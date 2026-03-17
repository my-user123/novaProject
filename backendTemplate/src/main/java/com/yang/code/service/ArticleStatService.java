package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.ArticleStat;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 文章统计服务接口
 *
 * @author yang
 */
public interface ArticleStatService extends IService<ArticleStat> {

    /**
     * 懒加载 把某篇文章的数据加载到redis里面  (防击穿、防穿透)
     *
     * @param articleId 文章id
     * @return Optional<ArticleStat>
     */
    Optional<ArticleStat> ensureArticleStatInRedis(Long articleId);


    Optional<Map<Long, Map<String, Object>>> ensureArticleStatInRedis(List<Long> articleIdList);
}
