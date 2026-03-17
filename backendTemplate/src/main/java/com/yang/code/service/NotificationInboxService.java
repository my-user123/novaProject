package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.dto.NotificationReadDTO;
import com.yang.code.domain.entity.NotificationInbox;
import com.yang.code.domain.vo.NotificationPageVO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 通知收件箱服务。
 * <p>
 * 职责分层：
 * 1. 持久化通知（离线可见）；
 * 2. 查询通知列表与未读数（给前端渲染红点/列表）；
 * 3. 标记已读（单条或批量/全部）。
 * </p>
 */
public interface NotificationInboxService extends IService<NotificationInbox> {

    /**
     * 创建一条“文章被点赞”的通知记录。
     *
     * @param targetUserId 通知接收人（文章作者）
     * @param actorUserId  触发人（点赞人）
     * @param actorName    触发人名称快照
     * @param articleId    文章ID
     * @param articleTitle 文章标题（可为空）
     * @param createTime   通知创建时间（为空则服务内补当前时间）
     * @return 入库后的通知实体（包含主键ID）
     */
    NotificationInbox createArticleLikeNotification(Long targetUserId,
                                                    Long actorUserId,
                                                    String actorName,
                                                    Long articleId,
                                                    String articleTitle,
                                                    LocalDateTime createTime);


    NotificationInbox createArticleCollectNotification(Long targetUserId,
                                                       Long actorUserId,
                                                       String actorName,
                                                       Long articleId,
                                                       String articleTitle,
                                                       LocalDateTime createTime);

    NotificationInbox createArticleCommentNotification(Long targetUserId,
                                                       Long actorUserId,
                                                       String actorName,
                                                       Long articleId,
                                                       String articleTitle,
                                                       LocalDateTime createTime);

    NotificationInbox createCommentReplyNotification(Long targetUserId,
                                                     Long actorUserId,
                                                     String actorName,
                                                     Long articleId,
                                                     String articleTitle,
                                                     LocalDateTime createTime);


    Map<Long, NotificationInbox> createInviteAsGroupNotification(List<Long> targetUserIdList,
                                                                 Long actorUserId,
                                                                 Long conversationId,
                                                                 String groupName,
                                                                 LocalDateTime createTime);

    /**
     * 分页查询某用户的通知列表。
     *
     * @param userId     当前登录用户ID
     * @param pageNum    页码（从1开始）
     * @param pageSize   每页条数
     * @param unreadOnly 是否仅查询未读
     * @return 通知分页结果
     */
    NotificationPageVO pageMyNotifications(Long userId, Integer pageNum, Integer pageSize, Boolean unreadOnly);

    /**
     * 统计某用户未读通知总数。
     *
     * @param userId 用户ID
     * @return 未读总数
     */
    Long countUnread(Long userId);

    /**
     * 标记通知为已读。
     *
     * @param userId 用户ID
     * @param dto    已读参数：支持全部已读或按ID批量已读
     */
    void markRead(Long userId, NotificationReadDTO dto);
}
