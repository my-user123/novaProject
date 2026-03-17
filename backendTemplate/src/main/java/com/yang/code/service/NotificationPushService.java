package com.yang.code.service;

import java.time.LocalDateTime;

/**
 * WebSocket 通知推送服务。
 * <p>
 * 注意：该服务只负责“实时推送”，不负责持久化。
 * 持久化由 NotificationInboxService 负责，二者组合后才能实现“在线实时 + 离线可见”。
 * </p>
 */
public interface NotificationPushService {

    /**
     * 推送“文章被点赞”通知到指定用户的个人队列。
     *
     * @param targetUserId   接收方用户ID（文章作者）
     * @param notificationId 通知主键ID（用于前端去重/已读回写）
     * @param actorUserId    触发人ID（点赞人）
     * @param actorName      触发人名称
     * @param articleId      文章ID
     * @param articleTitle   文章标题
     * @param createdAt      通知创建时间（通常与入库时间一致）
     */
    void pushArticleLike(Long targetUserId,
                         Long notificationId,
                         Long actorUserId,
                         String actorName,
                         Long articleId,
                         String articleTitle,
                         LocalDateTime createdAt);


    void pushArticleCollect(Long targetUserId,
                            Long notificationId,
                            Long actorUserId,
                            String actorName,
                            Long articleId,
                            String articleTitle,
                            LocalDateTime createdAt);

    void pushArticleComment(Long targetUserId,
                            Long notificationId,
                            Long actorUserId,
                            String actorName,
                            Long articleId,
                            String articleTitle,
                            LocalDateTime createdAt);

    void pushCommentReply(Long targetUserId,
                          Long notificationId,
                          Long actorUserId,
                          String actorName,
                          Long articleId,
                          String articleTitle,
                          LocalDateTime createdAt);

    void pushInviteAsGroup(Long targetUserId,
                           Long notificationId,
                           Long actorUserId,
                           String actorName,
                           Long conversationId,
                           String groupName,
                           LocalDateTime createdAt);
}
