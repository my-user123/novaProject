package com.yang.code.domain.vo;

import lombok.Data;

@Data
public class FavoriteFolderVO {
    /**
     * 收藏夹的id
     */
    private Long id;

    /**
     * 用户id
     */
    private Long userId;
    /**
     * 收藏夹名
     */
    private String name;

    /**
     * 收藏夹描述
     */
    private String description;

    /**
     * 是否公开：0-私密，1-公开
     */
    private Integer isPublic;

    /**
     * 文章数量（冗余字段 ，代表这个收藏夹下面有几篇文章）
     * 新增/取消收藏的时候，更新
     */
    private Integer articleCount;


}
