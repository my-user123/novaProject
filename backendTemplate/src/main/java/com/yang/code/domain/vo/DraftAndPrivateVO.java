package com.yang.code.domain.vo;

import lombok.Data;

import java.util.List;

@Data
public class DraftAndPrivateVO {
    private List<ProfileSimpleArticleVO> articleList;

    /**
     * 分页查询相关参数
     */
    // 总条数=文章总数
    private Long total;
    //当前页
    private Long current;
    // 总页数
    private Long pages;
}
