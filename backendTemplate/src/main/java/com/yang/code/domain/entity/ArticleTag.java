package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文章-标签关联实体（对应 article_tag 表）
 *
 * @author yang
 */
@Data
@TableName("article_tag")
public class ArticleTag implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    /**
     * 文章的id
     */
    private Long articleId;
    /**
     * 文章对应的tags的id  可能是一对一 也可能是一对多
     */
    private Long tagId;
    private LocalDateTime createTime;
}
