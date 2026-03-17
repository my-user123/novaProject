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
 * 用户黑名单实体（对应 user_block 表）
 *
 * @author yang
 */
@Data
@TableName("user_block")
public class UserBlock implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long blockerId;
    private Long blockedId;

    private LocalDateTime createTime;

    /**
     * 逻辑删除字段
     */
    @TableLogic
    private Integer deleted;
}
