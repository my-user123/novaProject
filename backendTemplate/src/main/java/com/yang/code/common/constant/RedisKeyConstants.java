package com.yang.code.common.constant;

/**
 * Redis Key 常量类
 * <p>
 * 统一管理系统中所有 Redis Key 的命名规范，避免 Key 散落各处、难以维护。
 * 命名规范：{业务模块}:{具体含义}:{唯一标识}
 * 例如：user:token:10001 表示用户 10001 的令牌信息
 * </p>
 *
 * @author yang
 */
public final class RedisKeyConstants {

    /**
     * 帖子搜索结果缓存（游标分页）
     * 类型：String
     * 完整Key示例：article:search:cat_1:score_88.5:id_100:size_10
     * 过期时间：建议 5分钟
     */
    public static final String ARTICLE_SEARCH_PREFIX = "article:search:";

    // ==================== 搜索与分类 ====================
    /**
     * 帖子基本信息缓存
     * 类型：String
     * 完整Key示例：post:info:100
     * 过期时间：30分钟
     */
    public static final String CATEGORY_INFO_PREFIX = "category:info:";
    /**
     * 帖子统计数据缓存（点赞数、收藏数、评论数、浏览数、热度分）
     * 类型：Hash
     * 完整Key示例：post:stats:100
     * 过期时间：不设置，由 allkeys-lru 策略自动淘汰
     * Hash字段：like_count / collect_count / comment_count / view_count / score
     */
    public static final String POST_STATS_PREFIX = "post:stats:";

    // ==================== 帖子统计与互动 ====================
    /**
     * 帖子统计数据增量缓存（用于定时任务同步，与 stats 分离，防止淘汰丢失）
     * 类型：Hash
     * 完整Key示例：post:delta:100
     * 过期时间：不设置，同步完由定时任务主动删除
     * Hash字段：like_count / collect_count / comment_count / view_count
     */
    public static final String POST_DELTA_PREFIX = "post:delta:";
    /**
     * 帖子脏数据桶（记录哪些帖子有待同步的增量数据）
     * 类型：Set
     * Key：固定值，全局唯一
     * 过期时间：不设置
     */
    public static final String POST_DIRTY_SET = "post:dirty";
    /**
     * 点赞过该帖子的用户ID集合（用于去重判断）
     * 类型：Set
     * 完整Key示例：post:like:users:100
     * 过期时间：不设置
     */
    public static final String POST_LIKE_USERS_PREFIX = "post:like:users:";
    /**
     * 收藏过该帖子的用户ID集合（用于去重判断）
     * 类型：Set
     * 完整Key示例：post:collect:users:100
     * 过期时间：不设置
     */
    public static final String POST_COLLECT_USERS_PREFIX = "post:collect:users:";
    /**
     * 评论统计增量缓存
     * 类型：Hash
     * 完整Key示例：comment:delta:1001
     * 过期时间：不设置，同步完由定时任务主动删除
     */
    public static final String COMMENT_DELTA_PREFIX = "comment:delta:";

    // ==================== 评论 ====================
    /**
     * 评论脏数据桶
     * 类型：Set
     * Key：固定值，全局唯一
     * 过期时间：不设置
     */
    public static final String COMMENT_DIRTY_SET = "comment:dirty";
    /**
     * 某篇帖子的评论区
     * 类型：String-String
     */
    public static final String ARTICLE_COMMENT_INFO = "post:comment:info:";
    /**
     * 用户统计数据（读缓存，展示用）
     * 类型：Hash
     * 完整Key示例：user:stats:1
     * 字段：fans_count / article_count / like_count / collect_count
     * 过期时间：不设置（allkeys-lru 淘汰）
     */
    public static final String USER_STATS_PREFIX = "user:stats:";

    // ==================== 用户统计 ====================
    /**
     * 用户统计空标记（防缓存穿透）
     * 类型：String
     * 完整Key示例：user:stats:null:1
     * 过期时间：60秒
     */
    public static final String USER_STATS_NULL_PREFIX = "user:stats:null:";
    /**
     * 用户脏数据桶（索引，记录哪些 userId 有待同步的增量）
     * 类型：Set
     * Key固定，全局唯一
     * 过期时间：不设置
     */
    public static final String USER_DIRTY_SET = "user:dirty";
    /**
     * 用户统计增量数据（同步用，记录各字段的增量）
     * 类型：Hash
     * 完整Key示例：user:delta:1
     * 字段：只存变化了的字段，如 fans_count / article_count
     * 过期时间：不设置（同步完主动删除）
     */
    public static final String USER_DELTA_PREFIX = "user:delta:";
    /**
     * 用户点赞过的评论集合前缀
     */
    public static final String USER_LIKE_COMMENT = "user:like:comment";
    /**
     * 用户点赞过的文章集合前缀
     * 完整Key示例：user:like:posts:100
     */
    public static final String USER_LIKE_POSTS_PREFIX = "user:like:posts:";
    /**
     * 用户收藏过的文章集合前缀
     * 完整Key示例：user:collect:posts:100
     */
    public static final String USER_COLLECT_POSTS_PREFIX = "user:collect:posts:";
    /**
     * 用户发送的验证码缓存前缀
     * 完整 Key 格式：email:code:{userId}
     */
    public static final String EMAIL_CODE_TOKEN_PREFIX = "email:code:";

    // ==================== 认证与用户信息 ====================
    /**
     * 业务缓存：用户信息缓存前缀（从数据库查询后缓存，展示主页等）
     * 完整 Key 格式：user:info:{userId}
     */
    public static final String USER_INFO_PREFIX = "user:info:";
    /**
     * 空标记（防缓存穿透）
     */
    public static final String USER_INFO_NULL_PREFIX = "user:info:null:";
    /**
     * 认证缓存：用户登录 Token 缓存前缀（用于验证登录态）
     * 完整 Key 格式：auth:user:token:{userId}:{jwtId}
     */
    public static final String AUTH_USER_TOKEN_PREFIX = "auth:user:token:";
    /**
     * 认证缓存：记录用户当前所有在线的 Token 身份证 (Set)
     * 完整 Key 格式：auth:user:sessions:{userId}
     */
    public static final String AUTH_USER_SESSIONS_PREFIX = "auth:user:sessions:";
    /**
     * 帖子统计数据初始化锁（防止并发重复回填Redis）
     * 类型：String（Redisson Lock）
     * 完整Key示例：lock:post:stats:init:100
     */
    public static final String LOCK_POST_STATS_INIT_PREFIX = "lock:post:stats:init:";

    // ==================== 分布式锁 ====================
    /**
     * 用户统计数据初始化锁（防止并发重复回填Redis）
     * 类型：String（Redisson Lock）
     * 完整Key示例：lock:user:stats:init:100
     */
    public static final String LOCK_USER_STATS_INIT_PREFIX = "lock:user:stats:init:";
    /**
     * 用户基本信息初始化锁（防止并发重复回填Redis）
     * 类型：String（Redisson Lock）
     */
    public static final String LOCK_USER_INFO_INIT_PREFIX = "lock:user:info:init:";
    /**
     * 用户统计同步定时任务分布式锁
     * Key固定，全局唯一
     */
    public static final String LOCK_SYNC_USER_STAT_TASK = "lock:sync:user:stat:task";
    /**
     * 帖子统计同步定时任务分布式锁
     * Key固定，全局唯一
     */
    public static final String LOCK_SYNC_POST_STAT_TASK = "lock:sync:post:stat:task";
    /**
     * 评论统计同步定时任务分布式锁
     * Key固定，全局唯一
     */
    public static final String LOCK_SYNC_COMMENT_STAT_TASK = "lock:sync:comment:stat:task";

    private RedisKeyConstants() {
    }

    // ==================== Key 构建工具方法 ====================
    public static String userInfo(Long userId) {
        return USER_INFO_PREFIX + userId;
    }

    public static String userInfoNull(Long userId) {
        return USER_INFO_NULL_PREFIX + userId;
    }

    public static String authUserToken(Long userId, String jwtId) {
        return AUTH_USER_TOKEN_PREFIX + userId + ":" + jwtId;
    }

    public static String authUserSessions(Long userId) {
        return AUTH_USER_SESSIONS_PREFIX + userId;
    }

    public static String userStats(Long userId) {
        return USER_STATS_PREFIX + userId;
    }

    public static String userStatsNull(Long userId) {
        return USER_STATS_NULL_PREFIX + userId;
    }

    public static String userDelta(Long userId) {
        return USER_DELTA_PREFIX + userId;
    }

    public static String userLikeComment(Long userId) {
        return USER_LIKE_COMMENT + userId;
    }

    public static String userLikePosts(Long userId) {
        return USER_LIKE_POSTS_PREFIX + userId;
    }

    public static String userCollectPosts(Long userId) {
        return USER_COLLECT_POSTS_PREFIX + userId;
    }

    public static String postStats(Long postId) {
        return POST_STATS_PREFIX + postId;
    }

    public static String postStatsNull(Long articleId) {
        return POST_STATS_PREFIX + "null:" + articleId;
    }

    public static String postDelta(Long postId) {
        return POST_DELTA_PREFIX + postId;
    }

    public static String postLikeUsers(Long postId) {
        return POST_LIKE_USERS_PREFIX + postId;
    }

    public static String postCollectUsers(Long postId) {
        return POST_COLLECT_USERS_PREFIX + postId;
    }

    public static String commentDelta(Long commentId) {
        return COMMENT_DELTA_PREFIX + commentId;
    }

    public static String categoryInfo(Long categoryId) {
        return CATEGORY_INFO_PREFIX + categoryId;
    }

    public static String lockPostStatsInit(Long postId) {
        return LOCK_POST_STATS_INIT_PREFIX + postId;
    }

    public static String lockUserInfoInit(Long userId) {
        return LOCK_USER_INFO_INIT_PREFIX + userId;
    }
}
