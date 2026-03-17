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
 * 专栏实体（对应 workspace 表）
 *
 * @author yang
 */
@Data
@TableName("workspace")
public class Workspace implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 创建者ID */
    private Long userId;

    /** 专栏名称 */
    private String name;

    /** 专栏简介 */
    private String description;

    /** 封面图URL */
    private String coverUrl;

    /** 文章数量（冗余字段 ，发布/删除文章时同步更新） */
    private Integer articleCount;

    /** 是否公开: 0-私密, 1-公开 */
    private Integer isPublic;

    private LocalDateTime createTime;

    @TableLogic
    private Integer deleted;
}
