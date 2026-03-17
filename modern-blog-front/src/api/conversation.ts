import request from './request';

/**
 * 建群请求体。
 */
export interface CreateGroupConversationDTO {
  title: string;
  memberIds: number[];
}

/**
 * 建群返回体。
 */
export interface ConversationOpenVO {
  conversationId: number;
}

/**
 * 会话列表项。
 */
export interface ConversationListItemVO {
  conversationId: number;
  conversationType: number;
  title: string;
  targetUserId?: number;
  targetUsername?: string;
  avatar?: string;
  lastMessage?: string;
  lastMessageId?: number;
  lastMessageType?: string;
  lastSenderId?: number;
  lastMessageTime?: string;
  unreadCount?: number;
  mute?: number;
}

/**
 * 打开单聊请求体。
 */
export interface OpenSingleConversationDTO {
  targetUserId: number;
}

export const conversationApi = {
  /**
   * 查询我的会话列表。
   */
  myList: () =>
    request.get<any, { data: ConversationListItemVO[] }>('/conversation/my/list'),

  /**
   * 打开单聊会话（存在则返回会话ID，不存在可能返回 null）。
   */
  openSingle: (data: OpenSingleConversationDTO) =>
    request.post<any, { data: ConversationOpenVO }>('/conversation/single/open', data),

  /**
   * 创建群聊。
   */
  createGroup: (data: CreateGroupConversationDTO) =>
    request.post<any, { data: ConversationOpenVO }>('/conversation/group/create', data),

  /**
   * 标记指定会话为已读。
   */
  markRead: (conversationId: number) =>
    request.patch<any, any>(`/conversation/${conversationId}/read`),
};
