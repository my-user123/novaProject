package com.yang.code.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 个人主页资料基础公共 VO (包含所有视角的通用字段)
 */
@Data
public class BaseProfileVO {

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

    /**
     * 被查看的用户 ID
     */
    private Long id;
    /**
     * 用户名
     */
    private String username;
    /**
     * 头像 URL
     */
    private String avatar;
    /**
     * 个性签名
     */
    private String bio;

    /**
     * 获赞总数
     */
    private Integer likeReceivedCount;
    /**
     * 关注数
     */
    private Integer followingCount;
    /**
     * 粉丝数
     */
    private Integer fansCount;
    /**
     * 文章数(我们这里规定：私密的不算文章总数里面)
     */
    private Integer articleCount;
    /**
     * 互关数 如果是0的话 前端就不显示几个互关
     */
    private Integer mutualFollowCount;
}