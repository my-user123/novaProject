package com.yang.code.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 个人主页资料实体 VO (视角：自己看自己)
 */
@Data
@EqualsAndHashCode(callSuper = true) // 必须加这个，保证 lombok 生成的 equals 和 hashCode 方法包含父类的字段
public class MyProfileVO extends BaseProfileVO {

    /**
     * 私密作品数 (可能是0，可能不是0)
     */
    private Long privateArticleCount;

    /**
     * 草稿箱里的草稿数(可能是0，可能不是0)
     */
    private Long draftArticleCount;

}