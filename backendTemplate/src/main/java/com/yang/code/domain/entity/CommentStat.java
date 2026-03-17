package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 评论统计实体（对应 comment_stat 表，与 comment 表一对一）
 *
 * @author yang
 */
@Data
@TableName("comment_stat")
public class CommentStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 某条评论的id
     */
    @TableId(value = "comment_id", type = IdType.INPUT)
    private Long commentId;

    private Integer likeCount;

    /**
     * 某条评论的回复数
     */
    private Integer responseCount;

    /** 热度得分，供一级评论排序使用 */
    private BigDecimal hotScore;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;


    @TableLogic
    private Integer deleted;
}
