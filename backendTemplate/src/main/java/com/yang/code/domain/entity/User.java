package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户实体（对应 user 表）
 * create_time / update_time 由数据库 DEFAULT / ON UPDATE CURRENT_TIMESTAMP 自动维护
 *
 * @author yang
 */
@Data
@TableName("user")
public class User implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户名 */
    private String username;

    /** 密码（BCrypt 哈希） */
    private String password;

    /** 头像 URL */
    private String avatar;

    /** 个性签名 */
    private String bio;

    /** 邮箱（唯一，用于登录） */
    private String email;

    /** 角色：0-管理员，1-普通用户 */
    private Integer role;

    /** 状态：0-正常，1-封禁 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
