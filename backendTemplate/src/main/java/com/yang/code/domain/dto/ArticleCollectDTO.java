package com.yang.code.domain.dto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
@Data
public class ArticleCollectDTO {

    @NotNull(message = "文章id不能为空")
    private Long articleId;

    /**
     * 收藏的时候 前端传过来用户选中的收藏夹的id 如果用户没有选中的话 就传入null  
     * 代表不把这个帖子添加到某一个收藏夹中
     * 取消收藏时可不传 后端自己通过帖子的id 去寻找这个帖子原来被收藏在哪个收藏夹里面
     */
    private Long folderId;

    /**
     * 1=收藏  0=取消收藏
     */
    @NotNull(message = "操作类型不能为空")
    @Min(value = 0, message = "action 只能是 0 或 1")
    @Max(value = 1, message = "action 只能是 0 或 1")
    private Integer action;
}