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
 * 评论实体（对应 comment 表）
 *
 * @author yang
 */
@Data
@TableName("comment")
public class Comment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 评论的唯一id
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 评论的帖子的id
     */
    private Long articleId;
    /**
     * 这条评论的发出者的id
     */
    private Long userId;

    /** 根评论 ID，0 表示自身为一级评论 */
    private Long rootId;

    /** 父评论 ID，0 表示无 */
    private Long parentId;

    /** 被回复者用户 ID，0 表示无
     * 不是0 则代表这个评论是评论帖子的  而不是一条回复
     * */
    private Long replyToUserId;

    private String content;
    private LocalDateTime createTime;

    @TableLogic
    private Integer deleted;
}
