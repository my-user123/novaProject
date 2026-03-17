package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 收藏明细实体（对应 favorite_item 表）
 * 不使用软删除，取消收藏直接 DELETE
 * 某个收藏文件夹（id）---->被收藏的文章的id(s)
 *
 * @author yang
 */
@Data
@TableName("favorite_item")
public class FavoriteItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 收藏夹的id
     */
    private Long folderId;
    /**
     * 收藏夹下的文章id  可能是一对一 也可能是一对多（一个收藏夹下有多篇文章）
     */
    private Long articleId;
    /**
     *  冗余字段，方便直接查某用户所有收藏
     * */
    private Long userId;
    private LocalDateTime createTime;
}
