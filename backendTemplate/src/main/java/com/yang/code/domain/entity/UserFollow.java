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
 * 用户关注关系实体（对应 user_follow 表）
 *
 * @author yang
 */
@Data
@TableName("user_follow")
public class UserFollow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 关注者 ID（粉丝）
     */
    private Long followerId;

    /**
     * 被关注者 ID（博主）
     */
    private Long followeeId;

    private LocalDateTime createTime;

    /**
     * 逻辑删除字段
     */
    @TableLogic
    private Integer deleted;
}
