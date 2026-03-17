package com.yang.code.domain.dto;

import lombok.Data;

/**
 * 查询自己主页的私密文章 或者 草稿箱
 */
@Data
public class MyProfileDTO {
    // 页码
    private Integer pageNum;

    // 每页的战术数量
    private Integer pageSize = 10;
}
