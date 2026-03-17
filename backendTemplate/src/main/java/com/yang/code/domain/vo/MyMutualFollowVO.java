package com.yang.code.domain.vo;

import lombok.Data;

@Data
public class MyMutualFollowVO {
    /**
     * id
     */
    private Long userId;
    /**
     * 用户名
     */
    private String userName;
    /**
     * 用户头像
     */
    private String userAvatar;
}
