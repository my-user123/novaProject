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
 * 文章实体（对应 article 表）
 *
 * @author yang
 */
@Data
@TableName("article")
public class Article implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 帖子的作者id
     */
    private Long authorId;

    /**
     * 帖子所属的分类id
     */
    private Long categoryId;

    /**
     * 帖子的标题
     */
    private String title;

    /** 摘要（为空时前端截取正文前 N 字展示） */
    private String summary;

    /** 封面图 URL */
    private String coverUrl;

    /** 正文内容（Markdown 或 HTML） */
    private String content;

    /**
     * 预计阅读时间（分钟），由后端自动计算：
     * 按 300 字/分钟估算，最小值为 1 分钟。
     * 前端不可传入该字段（Service 写入前自动覆盖）。
     */
    private Integer readTime;

    /** 状态：0-草稿，1-已发布，2-审核中，3-下架 */
    private Integer status;

    /** 是否置顶：0-否，1-是；每位用户最多 3 篇置顶 */
    private Integer isTop;

    /**
     * 所属专栏ID（null = 不属于任何专栏，即"默认"）
     */
    private Long workspaceId;

    /** 是否公开：0-私密, 1-公开（默认1） */
    private Integer isPublic;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;

    /**
     * 计算预计阅读时间并写入 readTime 字段。
     * 调用时机：Service 层保存/更新文章之前。
     */
    public void calcReadTime() {
        if (this.content == null || this.content.isBlank()) {
            this.readTime = 1;
            return;
        }
        // 去除 HTML 标签后按中英文混合 300 字/分钟估算
        String text = this.content.replaceAll("<[^>]+>", "");
        this.readTime = (int) Math.max(1, Math.ceil((double) text.length() / 300));
    }
}
