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
 * 文章点赞记录实体（对应 article_like 表）
 * 不使用软删除，取消点赞直接 DELETE
 *
 * @author yang
 */
@Data
@TableName("article_like")
public class ArticleLike implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户id
     */
    private Long userId;
    /**
     * 被喜欢的文章的id
     */
    private Long articleId;
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;
}
