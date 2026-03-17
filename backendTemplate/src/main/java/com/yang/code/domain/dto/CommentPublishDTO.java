package com.yang.code.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CommentPublishDTO {
    /**
     * 1. 帖子/视频的 ID (必须)
     */
    @NotNull(message = "帖子ID不能为空")
    private Long articleId;

    /**
     * 2. 根评论的 ID
     * - 如果是一级评论（直接评论视频），传 null。
     * - 如果是二级、三级、N级评论，这里永远传那条最顶层的一级评论的 ID！
     * （作用：为了在数据库里直接通过 root_id 把某条一级评论下的所有子孙评论一次性查出来，避免递归）
     */
    private Long rootCommentId;

    /**
     * 3. 直接回复的那条评论的 ID
     * - 如果是一级评论，传null。
     * - 如果是 B 回复 A (A是一级评论)，这里传 A 的 ID。
     * - 如果是 C 回复 B (B是二级评论)，这里传 B 的 ID。
     */
    private Long replyCommentId;

    /**
     * 4. 目标用户的 ID (可选，但强烈建议加)
     * - 也就是你回复的那个人是谁。
     * （作用：后端收到这条评论后，可以直接发系统通知给这个 targetUserId，
     * 而不需要再去查一次 replyCommentId 对应的是谁，减少一次 DB IO）
     */
    private Long targetUserId;

    /**
     * 5. 评论内容
     */
    @NotBlank(message = "评论内容不能为空")
    @Size(max = 1000, message = "评论内容过长")
    private String content;
}
