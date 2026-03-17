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
 * 收藏夹实体（对应 favorite_folder 表）
 * @author yang
 * 某一个用户（userid）  ---->对应用户的收藏夹的id(s) names
 */
@Data
@TableName("favorite_folder")
public class FavoriteFolder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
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

    /** 是否公开：0-私密，1-公开 */
    private Integer isPublic;

    /** 文章数量（冗余字段 ，代表这个收藏夹下面有几篇文章）
     * 新增/取消收藏的时候，更新
     * */
    private Integer articleCount;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
