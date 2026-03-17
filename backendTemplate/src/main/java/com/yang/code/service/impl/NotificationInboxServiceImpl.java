package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.dto.NotificationReadDTO;
import com.yang.code.domain.entity.NotificationInbox;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.vo.NotificationPageVO;
import com.yang.code.domain.vo.NotificationVO;
import com.yang.code.mapper.NotificationInboxMapper;
import com.yang.code.mapper.UserMapper;
import com.yang.code.service.NotificationInboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 通知收件箱服务实现。
 * <p>
 * 实现策略：
 * 1. 先入库，再推送（保证离线可见）；
 * 2. 查询时默认按时间倒序；
 * 3. 已读更新带 userId 条件，避免越权修改他人通知。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class NotificationInboxServiceImpl extends
        ServiceImpl<NotificationInboxMapper, NotificationInbox>
        implements NotificationInboxService {

    private static final String TYPE_ARTICLE_LIKE = "article_like";
    private static final String TYPE_ARTICLE_COLLECT = "article_collect";
    private static final String TYPE_ARTICLE_COMMENT = "article_comment";
    private static final String TYPE_COMMENT_REPLY = "comment_reply";
    private static final String INVITE_AS_GROUP = "invite_as_group";
    private final UserMapper userMapper;

    /**
     * 持久化“文章被点赞”通知。
     */
    @Override
    public NotificationInbox createArticleLikeNotification(Long targetUserId,
                                                           Long actorUserId,
                                                           String actorName,
                                                           Long articleId,
                                                           String articleTitle,
                                                           LocalDateTime createTime) {
        NotificationInbox notification = new NotificationInbox();
        notification.setUserId(targetUserId);
        notification.setActorId(actorUserId);
        notification.setActorName(actorName);
        notification.setType(TYPE_ARTICLE_LIKE);
        notification.setBizId(articleId);
        notification.setTitle(actorName + " 赞了你的文章");
        notification.setContent(articleTitle == null ? actorName + " 赞了你的文章" : actorName + " 赞了你的文章《" + articleTitle + "》");
        //默认这条消息是未读的状态
        notification.setIsRead(0);
        notification.setCreateTime(createTime == null ? LocalDateTime.now() : createTime);
        this.save(notification);
        return notification;
    }

    @Override
    public NotificationInbox createArticleCollectNotification(Long targetUserId, Long actorUserId, String actorName, Long articleId, String articleTitle, LocalDateTime createTime) {
        NotificationInbox notification = new NotificationInbox();
        notification.setUserId(targetUserId);
        notification.setActorId(actorUserId);
        notification.setActorName(actorName);
        notification.setType(TYPE_ARTICLE_COLLECT);
        notification.setBizId(articleId);
        notification.setTitle(actorName + " 收藏了你的文章");
        notification.setContent(articleTitle == null ?
                actorName + " 收藏了你的文章" : actorName + " 收藏了你的文章《" + articleTitle + "》");
        //默认这条消息是未读的状态
        notification.setIsRead(0);
        notification.setCreateTime(createTime == null ? LocalDateTime.now() : createTime);
        this.save(notification);
        return notification;
    }

    @Override
    public NotificationInbox createArticleCommentNotification(Long targetUserId,
                                                              Long actorUserId,
                                                              String actorName,
                                                              Long articleId,
                                                              String articleTitle,
                                                              LocalDateTime createTime) {
        NotificationInbox notification = new NotificationInbox();
        notification.setUserId(targetUserId);
        notification.setActorId(actorUserId);
        notification.setActorName(actorName);
        notification.setType(TYPE_ARTICLE_COMMENT);
        notification.setBizId(articleId);
        notification.setTitle(actorName + " 评论了你的文章");
        notification.setContent(articleTitle == null ?
                actorName + " 评论了你的文章" : actorName + " 评论了你的文章《" + articleTitle + "》");
        notification.setIsRead(0);
        notification.setCreateTime(createTime == null ? LocalDateTime.now() : createTime);
        this.save(notification);
        return notification;
    }

    @Override
    public NotificationInbox createCommentReplyNotification(Long targetUserId,
                                                            Long actorUserId,
                                                            String actorName,
                                                            Long articleId,
                                                            String articleTitle,
                                                            LocalDateTime createTime) {
        NotificationInbox notification = new NotificationInbox();
        notification.setUserId(targetUserId);
        notification.setActorId(actorUserId);
        notification.setActorName(actorName);
        notification.setType(TYPE_COMMENT_REPLY);
        notification.setBizId(articleId);
        notification.setTitle(actorName + " 回复了你的评论");
        notification.setContent(articleTitle == null ?
                actorName + " 回复了你的评论" : actorName + " 在《" + articleTitle + "》里回复了你的评论");
        notification.setIsRead(0);
        notification.setCreateTime(createTime == null ? LocalDateTime.now() : createTime);
        this.save(notification);
        return notification;
    }

    @Override
    public Map<Long, NotificationInbox> createInviteAsGroupNotification(
            List<Long> targetUserIdList,
            Long actorUserId,
            Long conversationId,
            String groupName,
            LocalDateTime createTime) {
        List<NotificationInbox> list = new ArrayList<>();
        User user = userMapper.selectById(actorUserId);
        if (user == null) throw new CustomException(ResultCode.BAD_REQUEST);
        String name = user.getUsername();
        String title = name + " 邀请你加入群聊";
        String content = name + "邀请你加入群聊：" + groupName;
        for (Long aLong : targetUserIdList) {
            NotificationInbox notification = new NotificationInbox();
            notification.setUserId(aLong);
            notification.setActorId(actorUserId);
            notification.setActorName(name);
            notification.setType(INVITE_AS_GROUP);
            notification.setBizId(conversationId);
            notification.setTitle(title);
            notification.setContent(content);
            notification.setIsRead(0);
            notification.setCreateTime(createTime == null ? LocalDateTime.now() : createTime);
            list.add(notification);
        }
        this.saveBatch(list);
        // 把list 转成一个map  key:aLong
        return list.stream().collect(Collectors.toMap(NotificationInbox::getUserId, item -> item));
    }


    /**
     * 分页查询当前用户通知。
     */
    @Override
    public NotificationPageVO pageMyNotifications(Long userId, Integer pageNum, Integer pageSize, Boolean unreadOnly) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);

        LambdaQueryWrapper<NotificationInbox> wrapper = new LambdaQueryWrapper<NotificationInbox>()
                .eq(NotificationInbox::getUserId, userId)
                .eq(Boolean.TRUE.equals(unreadOnly), NotificationInbox::getIsRead, 0)
                .orderByDesc(NotificationInbox::getCreateTime)
                .orderByDesc(NotificationInbox::getId);


        // 执行分页查询
        Page<NotificationInbox> page = this.page(new Page<>(pn, ps), wrapper);

        List<NotificationVO> list = page.getRecords().stream().map(item -> {
            NotificationVO vo = new NotificationVO();
            BeanUtils.copyProperties(item, vo);
            return vo;
        }).collect(Collectors.toList());

        NotificationPageVO result = new NotificationPageVO();
        result.setTotal(page.getTotal());
        result.setCurrent(page.getCurrent());
        result.setPages(page.getPages());
        result.setList(list);
        return result;
    }

    /**
     * 统计当前用户未读总数。
     */
    @Override
    public Long countUnread(Long userId) {
        return this.count(new LambdaQueryWrapper<NotificationInbox>()
                .eq(NotificationInbox::getUserId, userId)
                .eq(NotificationInbox::getIsRead, 0));
    }

    /**
     * 标记已读：支持全部已读或指定通知ID批量已读。
     */
    @Override
    public void markRead(Long userId, NotificationReadDTO dto) {
        if (dto == null) {
            throw new CustomException("请求参数不能为空");
        }

        LocalDateTime now = LocalDateTime.now();

        if (Boolean.TRUE.equals(dto.getReadAll())) {
            this.update(new LambdaUpdateWrapper<NotificationInbox>()
                    .eq(NotificationInbox::getUserId, userId)
                    .eq(NotificationInbox::getIsRead, 0)
                    .set(NotificationInbox::getIsRead, 1)
                    .set(NotificationInbox::getReadTime, now));
            return;
        }

        List<Long> ids = dto.getNotificationIds();
        if (CollectionUtils.isEmpty(ids)) {
            throw new CustomException("请选择要标记已读的通知");
        }

        this.update(new LambdaUpdateWrapper<NotificationInbox>()
                .eq(NotificationInbox::getUserId, userId)
                .in(NotificationInbox::getId, ids)
                .eq(NotificationInbox::getIsRead, 0)
                .set(NotificationInbox::getIsRead, 1)
                .set(NotificationInbox::getReadTime, now));
    }
}
