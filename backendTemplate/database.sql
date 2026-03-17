-- ==========================================================
-- 1. 创建数据库并设置字符集为 utf8mb4 
-- ==========================================================
CREATE DATABASE IF NOT EXISTS `blog_platform` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE `blog_platform`;

-- 设置外键检查为0，方便删除重建表
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ==========================================================
-- 2. 删除已存在的表 (保证脚本可以多次重复执行)
-- ==========================================================
DROP TABLE IF EXISTS `user`;
DROP TABLE IF EXISTS `user_stat`;
DROP TABLE IF EXISTS `user_follow`;
DROP TABLE IF EXISTS `user_block`;
DROP TABLE IF EXISTS `category`;
DROP TABLE IF EXISTS `tag`;
DROP TABLE IF EXISTS `workspace`;
DROP TABLE IF EXISTS `article`;
DROP TABLE IF EXISTS `article_tag`;
DROP TABLE IF EXISTS `article_stat`;
DROP TABLE IF EXISTS `article_like`;
DROP TABLE IF EXISTS `favorite_folder`;
DROP TABLE IF EXISTS `favorite_item`;
DROP TABLE IF EXISTS `comment`;
DROP TABLE IF EXISTS `comment_stat`;
DROP TABLE IF EXISTS `mq_event_log`;
DROP TABLE IF EXISTS `notification_inbox`;
DROP TABLE IF EXISTS `chat_export_task`;
DROP TABLE IF EXISTS `message_read_receipt`;
DROP TABLE IF EXISTS `single_chat_rule`;
DROP TABLE IF EXISTS `conversation_invite`;
DROP TABLE IF EXISTS `chat_message`;
DROP TABLE IF EXISTS `conversation_member`;
DROP TABLE IF EXISTS `conversation`;


-- ==========================================================
-- 3. 建表语句 - 用户域 (User Domain)
-- ==========================================================
-- 3.1 用户基础表
CREATE TABLE `user`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户的主键ID',
    `username`    VARCHAR(32)     NOT NULL COMMENT '用户名',
    `avatar`      VARCHAR(255)             DEFAULT '' COMMENT '头像URL',
    `bio`         VARCHAR(255)             DEFAULT '' COMMENT '个性签名',
    `email`       VARCHAR(64)     NOT NULL COMMENT '邮箱（登录使用）',
    `role`        TINYINT         NOT NULL DEFAULT 1 COMMENT '角色: 0-管理员, 1-普通用户',
    `status`      TINYINT         NOT NULL DEFAULT 0 COMMENT '状态: 0-正常, 1-封禁',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-正常, 1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_email` (`email`) -- 邮箱添加唯一索引
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='用户基础表';

-- 3.2 用户统计表 (热数据)
CREATE TABLE `user_stat`
(
    `user_id`                 BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `article_count`           INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '发布文章总数',
    `following_count`         INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '关注数',
    `follower_count`          INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '粉丝数',
    `like_received_count`     INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '获赞总数',
    `favorite_received_count` INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '被收藏总数',
    `create_time`             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='用户数据统计表';

-- 3.3 用户关注表
CREATE TABLE `user_follow`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `follower_id` BIGINT UNSIGNED NOT NULL COMMENT '关注者ID (粉丝)',
    `followee_id` BIGINT UNSIGNED NOT NULL COMMENT '被关注者ID (博主)',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_follow` (`follower_id`, `followee_id`),
    KEY `idx_followee` (`followee_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='用户关注关系表';

-- 3.4 用户黑名单表
CREATE TABLE `user_block`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `blocker_id`  BIGINT UNSIGNED NOT NULL COMMENT '拉黑者ID',
    `blocked_id`  BIGINT UNSIGNED NOT NULL COMMENT '被拉黑者ID',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_block` (`blocker_id`, `blocked_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='用户拉黑关系表';


-- ==========================================================
-- 4. 建表语句 - 内容域 (Content Domain)
-- ==========================================================
-- 4.1 分类表
-- 管理平台的**“顶层频道”或“大板块”**
CREATE TABLE `category`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(32)     NOT NULL COMMENT '分类名称',
    `sort`        INT             NOT NULL DEFAULT 0 COMMENT '排序(越大越靠前)',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-正常, 1-删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章分类表';

-- 4.2 标签表
CREATE TABLE `tag`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(32)     NOT NULL COMMENT '标签名称',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章标签表';

-- 4.2.5 专栏表
CREATE TABLE `workspace`
(
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '创建者ID',
    `name`          VARCHAR(64)     NOT NULL COMMENT '专栏名',
    `description`   VARCHAR(256)             DEFAULT '' COMMENT '简介',
    `cover_url`     VARCHAR(255)             DEFAULT '' COMMENT '封面图',
    `article_count` INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '文章数量（冗余字段）',
    `is_public`     TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '是否公开: 0-私密, 1-公开',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `deleted`       TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='用户专栏表';

-- 4.3 文章基础表
CREATE TABLE `article`
(
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `author_id`    BIGINT UNSIGNED NOT NULL COMMENT '作者ID',
    `category_id`  BIGINT UNSIGNED NOT NULL COMMENT '分类ID',
    `title`        VARCHAR(128)    NOT NULL COMMENT '文章标题',
    `content`      LONGTEXT        NOT NULL COMMENT '文章正文（Markdown或HTML格式）',
    `status`       TINYINT         NOT NULL DEFAULT 1 COMMENT '状态: 0-草稿, 1-已发布, 2-审核中, 3-下架',
    `is_top`       TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否置顶: 0-否, 1-是',
    `workspace_id` BIGINT UNSIGNED NULL COMMENT '所属专栏ID，NULL=不属于任何专栏',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_author` (`author_id`),
    KEY `idx_category` (`category_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章基础表';

-- 4.4 文章-标签 关联表
CREATE TABLE `article_tag`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `article_id`  BIGINT UNSIGNED NOT NULL COMMENT '文章ID',
    `tag_id`      BIGINT UNSIGNED NOT NULL COMMENT '标签ID',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_article_tag` (`article_id`, `tag_id`),
    KEY `idx_tag_id` (`tag_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章-标签关联表';


-- ==========================================================
-- 5. 建表语句 - 统计域 (Stats Domain)
-- ==========================================================
-- 5.1 文章统计表 (热数据)
CREATE TABLE `article_stat`
(
    `article_id`     BIGINT UNSIGNED NOT NULL COMMENT '文章ID',
    `view_count`     BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '浏览量',
    `like_count`     BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '点赞数',
    `favorite_count` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '收藏数',
    `comment_count`  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '评论数',
    -- 热度分：由定时任务根据各指标加权计算后写入，供首页「热门」排序使用
    -- 参考公式：score = view*0.3 + like*2 + favorite*1.8 + comment*1.5 - 时间衰减
    `hot_score`      DECIMAL(12, 4)  NOT NULL DEFAULT 0 COMMENT '热度得分（定时任务更新）',
    `create_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`article_id`),
    KEY `idx_hot_score` (`hot_score`),
    KEY `idx_view` (`view_count`),
    KEY `idx_like` (`like_count`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章数据统计表';


-- ==========================================================
-- 6. 建表语句 - 互动域 (Interaction Domain)
-- ==========================================================
-- 6.1 文章点赞表
-- 不使用软删除：取消点赞时直接 DELETE，避免与唯一索引冲突导致无法二次点赞
CREATE TABLE `article_like`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '点赞用户ID',
    `article_id`  BIGINT UNSIGNED NOT NULL COMMENT '被点赞文章ID',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_article` (`user_id`, `article_id`),
    KEY `idx_article_id` (`article_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章点赞记录表';

-- 6.2 收藏夹表
CREATE TABLE `favorite_folder`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '归属用户ID',
    `name`        VARCHAR(64)     NOT NULL COMMENT '收藏夹名称',
    `description` VARCHAR(256)             DEFAULT '' COMMENT '收藏夹描述',
    `is_public`   TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '是否公开: 0-私密, 1-公开',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='用户收藏夹表';

-- 6.3 收藏明细表
-- 不使用软删除：取消收藏时直接 DELETE，原因同 article_like
CREATE TABLE `favorite_item`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `folder_id`   BIGINT UNSIGNED NULL COMMENT '收藏夹ID（可空，表示未归档到具体收藏夹）',
    `article_id`  BIGINT UNSIGNED NOT NULL COMMENT '文章ID',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '操作用户ID(冗余字段，方便直接查某用户收藏)',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_article` (`user_id`, `article_id`),
    KEY `idx_user_article` (`user_id`, `article_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章收藏明细表';

-- 6.4 评论基础表
CREATE TABLE `comment`
(
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `article_id`       BIGINT UNSIGNED NOT NULL COMMENT '文章ID',
    `user_id`          BIGINT UNSIGNED NOT NULL COMMENT '评论者ID',
    `root_id`          BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '根评论ID（0表示自己是一级评论）',
    `parent_id`        BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '父评论ID（0表示没有父评论）',
    `reply_to_user_id` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '被回复者用户ID（0表示无）',
    `content`          VARCHAR(1024)   NOT NULL COMMENT '评论内容',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `deleted`          TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_article_id` (`article_id`),
    KEY `idx_root_id` (`root_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='评论基础表';

-- 6.5 评论统计表（将高频写字段从评论基础表分离，减少锁竞争）
CREATE TABLE `comment_stat`
(
    `comment_id`  BIGINT UNSIGNED NOT NULL COMMENT '评论ID（与comment表一对一）',
    `like_count`  INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '点赞数',
    -- 热度分：供一级评论排序使用（楼中楼按时间排即可）
    -- 参考公式：score = like_count * 2 - 时间衰减
    `hot_score`   DECIMAL(10, 4)  NOT NULL DEFAULT 0 COMMENT '热度得分（定时任务更新）',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`comment_id`),
    KEY `idx_hot_score` (`hot_score`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='评论数据统计表';

-- 6.6 MQ 消费幂等日志表
-- 用 event_id 唯一约束保证消息只会被首次处理一次
CREATE TABLE `mq_event_log`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `event_id`    VARCHAR(64)     NOT NULL COMMENT '消息事件ID（幂等键）',
    `event_type`  VARCHAR(32)     NOT NULL COMMENT '事件类型，如 LIKE/COLLECT',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_event_id` (`event_id`),
    KEY `idx_event_type` (`event_type`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='MQ 消费幂等日志表';

-- 6.7 通知收件箱表（离线可见）
CREATE TABLE `notification_inbox`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '通知接收人ID 通知的接收者 ',
    `actor_id`    BIGINT UNSIGNED          DEFAULT NULL COMMENT '触发人ID 谁干的',
    `actor_name`  VARCHAR(64)     NOT NULL DEFAULT '' COMMENT '触发人名称快照',
    `type`        VARCHAR(32)     NOT NULL COMMENT '通知类型，如 article_like',
    `biz_id`      BIGINT UNSIGNED          DEFAULT NULL COMMENT '业务ID，如 articleId',
    `title`       VARCHAR(128)    NOT NULL DEFAULT '' COMMENT '通知标题',
    `content`     VARCHAR(255)    NOT NULL DEFAULT '' COMMENT '通知内容',
    `is_read`     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否已读：0-未读,1-已读',
    `read_time`   DATETIME                 DEFAULT NULL COMMENT '已读时间',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_read_time` (`user_id`, `is_read`, `create_time`),
    KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='通知收件箱表';

-- 6.8 会话表（统一单聊与群聊）
CREATE TABLE `conversation`
(
    `id`                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '会话ID',
    `type`              TINYINT         NOT NULL COMMENT '会话类型：1-single，2-group',
    `title`             VARCHAR(64)              DEFAULT NULL COMMENT '群聊名称，单聊可空',
    `owner_id`          BIGINT UNSIGNED          DEFAULT NULL COMMENT '群主ID，单聊可空',
    `last_message_id`   BIGINT UNSIGNED          DEFAULT NULL COMMENT '最后一条消息ID',
  `last_message_preview` VARCHAR(255)          DEFAULT NULL COMMENT '最后一条消息预览文案',
  `last_message_type` VARCHAR(16)              DEFAULT NULL COMMENT '最后消息类型：text/image/file/system',
  `last_sender_id`    BIGINT UNSIGNED          DEFAULT NULL COMMENT '最后消息发送人ID',
    `last_message_time` DATETIME                 DEFAULT NULL COMMENT '最后消息时间',
    `status`            TINYINT         NOT NULL DEFAULT 0 COMMENT '状态：0-normal，1-archived，2-closed',
    `create_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_type_last_time` (`type`, `last_message_time`),
    KEY `idx_last_message_time` (`last_message_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='会话表';

-- 6.9 会话成员表（参与关系 + 已读游标 + 未读统计）
CREATE TABLE `conversation_member`
(
    `id`                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `conversation_id`        BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
    `user_id`                BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `role`                   TINYINT         NOT NULL DEFAULT 3 COMMENT '成员角色：1-owner，2-admin，3-member',
    `join_time`              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    `mute`                   TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否免打扰：0-否，1-是',
    `last_read_message_id`   BIGINT UNSIGNED          DEFAULT NULL COMMENT '最后已读消息ID',
    `unread_count`           INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '未读数（冗余）',
    `unread_mention_count`   INT UNSIGNED    NOT NULL DEFAULT 0 COMMENT '群聊@未读数（预留）',
    `create_time`            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_conv_user` (`conversation_id`, `user_id`),
    KEY `idx_user_time` (`user_id`, `update_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='会话成员表';

-- 6.10 聊天消息表
CREATE TABLE `chat_message`
(
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '消息ID',
    `conversation_id` BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
    `sender_id`       BIGINT UNSIGNED NOT NULL COMMENT '发送者ID',
    `message_type`    VARCHAR(16)     NOT NULL COMMENT '消息类型：text/image/file/system',
    `content`         LONGTEXT        NOT NULL COMMENT '消息内容（文本或JSON）',
    `client_msg_id`   VARCHAR(64)     NOT NULL COMMENT '客户端幂等ID',
    `send_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    `status`          TINYINT         NOT NULL DEFAULT 0 COMMENT '消息状态：0-normal，1-recalled，2-deleted',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_client_msg` (`sender_id`, `client_msg_id`),
    KEY `idx_conv_id_id` (`conversation_id`, `id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='聊天消息表';

-- 6.11 会话邀请表（群聊邀请流程）
CREATE TABLE `conversation_invite`
(
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `conversation_id` BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
    `inviter_id`      BIGINT UNSIGNED NOT NULL COMMENT '邀请人ID',
    `invitee_id`      BIGINT UNSIGNED NOT NULL COMMENT '被邀请人ID',
    `status`          TINYINT         NOT NULL DEFAULT 0 COMMENT '状态：0-pending，1-accepted，2-rejected，3-expired',
    `expire_time`     DATETIME                 DEFAULT NULL COMMENT '过期时间',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_conv_invitee_status` (`conversation_id`, `invitee_id`, `status`),
    KEY `idx_invitee_status` (`invitee_id`, `status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='会话邀请表';

-- 6.12 单聊规则表（未互关可发一句，回复后解锁）
CREATE TABLE `single_chat_rule`
(
    `id`                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_a`            BIGINT UNSIGNED NOT NULL COMMENT '用户A（约定小ID）',
    `user_b`            BIGINT UNSIGNED NOT NULL COMMENT '用户B（约定大ID）',
    `state`             TINYINT         NOT NULL DEFAULT 1 COMMENT '规则状态：0-normal，1-limited，2-blocked',
    `first_sender_id`   BIGINT UNSIGNED          DEFAULT NULL COMMENT '受限状态首发用户ID',
    `first_message_id`  BIGINT UNSIGNED          DEFAULT NULL COMMENT '受限状态首条消息ID',
    `unlocked_by_reply` TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否因回复解锁：0-否，1-是',
    `create_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_pair` (`user_a`, `user_b`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='单聊规则表';

-- 6.13 消息已读回执表（需要按“具体已读明细”查询时使用）
CREATE TABLE `message_read_receipt`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `message_id`  BIGINT UNSIGNED NOT NULL COMMENT '消息ID',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '已读用户ID',
    `read_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '已读时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_message_user` (`message_id`, `user_id`),
    KEY `idx_user_read_time` (`user_id`, `read_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='消息已读回执表';

-- 6.14 聊天导出任务表
CREATE TABLE `chat_export_task`
(
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '任务ID',
    `user_id`         BIGINT UNSIGNED NOT NULL COMMENT '任务发起用户ID',
    `conversation_id` BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
    `format`          VARCHAR(16)     NOT NULL COMMENT '导出格式：json/csv/txt',
    `status`          VARCHAR(16)     NOT NULL DEFAULT 'pending' COMMENT '任务状态：pending/running/success/failed/expired',
    `file_url`        VARCHAR(255)             DEFAULT NULL COMMENT '导出文件地址',
    `progress`        TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '进度：0-100',
    `expire_time`     DATETIME                 DEFAULT NULL COMMENT '导出文件过期时间',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_status` (`user_id`, `status`),
    KEY `idx_conversation` (`conversation_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='聊天导出任务表';

-- ============================================================
-- 7. 恢复外键检查
-- ============================================================
SET FOREIGN_KEY_CHECKS = 1;
