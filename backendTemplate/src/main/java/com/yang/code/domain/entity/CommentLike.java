package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("comment_like")
public class CommentLike  implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键自增ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 点赞的用户ID
     */
    private Long userId;

    /**
     * 被点赞的评论ID
     */
    private Long commentId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 逻辑删除标识：0-未删除，1-已删除
     */
    @TableLogic
    private Integer deleted;
}