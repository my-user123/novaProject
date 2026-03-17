package com.yang.code.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class SubCommentVO {
    // === 基础评论信息 ===
    // 评论的id
    private Long id;
    private String content;
    private LocalDateTime createTime;

    // === 发布者信息 ===
    private Long userId;
    private String userName;
    private String avatar;

    // === 被回复人信息（解决楼中楼的核心） ===
    private Long replyToUserId;
    // 如果是直接回复楼主，这个字段是 null；如果是回复其他网友，这里就有名字
    private String replyToUserName;

    // === 统计与交互信息 ===
    private Integer likeCount;
    private Boolean isLiked; // 当前用户是否点赞
}