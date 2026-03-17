package com.yang.code.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 个人主页资料实体 VO (视角：访客看作者)
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserProfileVO extends BaseProfileVO {

    /**
     * 如果登陆了，查看是否：自己关注了这个作者
     */
    private boolean iFollowU;

    /**
     * 同时查看对方是否关注了自己（如果也关注了，就是显示互相关注）
     */
    private boolean uFollowI;

    /**
     * 如果登陆了，是否拉黑了这个作者！
     */
    private boolean iBlockU;

    /**
     * 如果登陆了，是否被这个作者拉黑了
     */
    private boolean uBlockI;

}