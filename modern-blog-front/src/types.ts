// 与后端 LoginVO 对应的用户信息类型
export interface User {
  id: number | string;
  username: string;
  email: string;
  avatar: string;
  role: number; // 0-admin, 1-normal
  token: string;
  expiresAt: number;
}

// 文章相关
export interface BlogPost {
  id: number | string;
  title: string;
  content: string;
  summary?: string;
  status: number;
  isTop?: number;
  createTime: string;
  updateTime: string;
  authorId: number;
  authorName?: string;
  authorAvatar?: string;
  categoryId: number;
  workspaceId?: number | null;
  categoryName?: string;
  coverImage?: string;
  coverUrl?: string;
  tags?: string[];
  readTime?: number;
  stat?: ArticleStat;
}

export interface ArticleFeedItem {
  id: number;
  title: string;
  coverUrl?: string;
  summary?: string;
  authorId: number;
  authorName?: string;
  authorAvatar?: string;
  hotScore?: number;
  createTime: string;
  readTime?: number;
  categoryId: number;
  categoryName?: string;
}

export interface ArticleCursorPage {
  list: ArticleFeedItem[];
  nextCursorScore?: number | null;
  nextCursorId?: number | null;
  hasMore?: boolean;
}

export interface ArticleStat {
  viewCount: number;
  likeCount: number;
  favoriteCount: number;
  commentCount: number;
  hotScore: number;
}

export interface Category {
  id: number;
  name: string;
  sort: number;
}

export interface FavoriteFolder {
  id: number;
  userId: number;
  name: string;
  description?: string;
  isPublic: number;
  articleCount: number;
}

export interface Comment {
  id: number;
  articleId?: number;
  userId?: number;
  username?: string;
  userAvatar?: string;
  userName?: string;
  avatar?: string;
  // 后端 CommentFeedVO 返回的字段
  authorId?: number;
  authorName?: string;
  authorAvatar?: string;
  rootId?: number;
  parentId?: number;
  replyToUserId?: number;
  replyToUserName?: string;
  content: string;
  createTime: string;
  likeCount?: number;
  isLiked?: boolean;
  responseCount?: number;
}

export interface NotificationItem {
  id: number;
  type: string;
  actorId?: number;
  actorName?: string;
  bizId?: number;
  title: string;
  content: string;
  isRead: number;
  createTime: string;
}

export interface NotificationPage {
  total: number;
  current: number;
  pages: number;
  list: NotificationItem[];
}

export interface NotificationReadDTO {
  readAll?: boolean;
  notificationIds?: number[];
}

/**
 * 文章互动类 WebSocket 推送体。
 */
export interface WsArticleNotificationPayload {
  notificationId: number;
  eventType: string;
  type: string;
  actorId?: number;
  actorName?: string;
  articleId?: number;
  articleTitle?: string;
  content?: string;
  isRead?: boolean;
  createdAt?: string;
}

/**
 * 通用通知类 WebSocket 推送体。
 */
export interface WsNotificationPayload {
  notificationId: number;
  eventType: string;
  type: string;
  actorId?: number;
  actorName?: string;
  bizId?: number;
  title?: string;
  content?: string;
  isRead?: boolean;
  createdAt?: string;
}

/**
 * 聊天消息类 WebSocket 推送体。
 */
export interface WsChatMessagePayload {
  id: number;
  conversationId: number;
  senderId: number;
  messageType: string;
  content: string;
  clientMsgId?: string;
  sendTime?: string;
  status?: number;
}

/**
 * 用户互关信息。
 */
export interface MyMutualFollowVO {
  userId: number;
  userName: string;
  userAvatar?: string;
}
