package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户统计实体（对应 user_stat 表，与 user 表一对一）
 *
 * @author yang
 */
@Data
@TableName("user_stat")
public class UserStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;

    private Integer articleCount;
    //关注数
    private Integer followingCount;
    //粉丝数
    private Integer fansCount;
    private Integer likeReceivedCount;
    //互相关注数量
    private Integer mutualFollowCount;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
