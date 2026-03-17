package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 文章统计实体（对应 article_stat 表，与 article 表一对一）
 *
 * @author yang
 */
@Data
@TableName("article_stat")
public class ArticleStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "article_id", type = IdType.INPUT)
    private Long articleId;

    private Long viewCount;
    private Long likeCount;
    private Long favoriteCount;
    private Long commentCount;

    /** 热度得分，由定时任务加权计算写入 */
    private BigDecimal hotScore;

    /**
     * 创建时间，也就是帖子的发布时间
     */
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
