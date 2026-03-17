package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 发布文章的请求参数
 */
@Data
public class ArticlePublishDTO {

    /**
     * 分类ID（必传）
     */
    @NotNull(message = "请选择文章分类")
    private Long categoryId;

    /**
     * 文章标题（必传）
     */
    @NotBlank(message = "文章标题不能为空")
    @Size(max = 20, message = "标题不能超过128个字符")
    private String title;

    /**
     * 文章摘要（可选，限20字）
     */
    @Size(max = 20, message = "摘要不能超过256个字符")
    private String summary;

    /**
     * 文章正文（必传）
     */
    @NotBlank(message = "文章内容不能为空")
    private String content;

    /**
     * 封面图URL（可选）
     */
    private String coverUrl;

    /**
     * 预估阅读时间（分钟，可选）
     */
    private Integer readTime;

    /**
     * 用户输入的标签（可选 可以为null）
     */
    private List<String> tags;

//    /**
//     * 状态：发布时固定为1，发布接口不需传此字段  前端不用传了
//     */
//    private Integer status = 1;

    /**
     * 所属专栏ID（可选，null = 不加入任何专栏）
     */
    private Long workspaceId;

    /**
     * 是否公开 0-私密, 1-公开 前端需要传
     */
    @NotNull(message = "请选择文章可见性")
    @Min(value = 0, message = "文章可见性非法")
    @Max(value = 1, message = "文章可见性非法")
    private Integer publicOfArticle;

}
