package com.yang.code.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.vo.ArticleFeedVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ArticleMapper extends BaseMapper<Article> {

    // 两张表联查 分别是文章表 和 文章数据表
    List<ArticleFeedVO> searchWithCursor(
            @Param("currentUserId") Long currentUserId,
            @Param("searchText") String searchText,
            @Param("categoryId") Integer categoryId,
            @Param("cursorScore") Double cursorScore,
            @Param("cursorId") Long cursorId,
            @Param("size") Integer size);


}
