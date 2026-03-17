import request from './request';

/**
 * 消息项。
 */
export interface MessageVO {
  id: number;
  conversationId: number;
  senderId: number;
  messageType: string;
  content: string;
  clientMsgId?: string;
  sendTime?: string;
  status: number;
}

/**
 * 消息分页返回体。
 */
export interface MessagePageVO {
  records: MessageVO[];
  nextCursor?: number | null;
  hasMore?: boolean;
}

/**
 * 发送消息请求体。
 */
export interface SendChatMessageDTO {
  conversationId?: number | null;
  targetUserId?: number | null;
  messageType: string;
  content: string;
  clientMsgId: string;
}

export const chatMessageApi = {
  /**
   * 拉取会话消息分页。
   */
  list: (params: { conversationId: number; cursorId?: number | null; size?: number }) =>
    request.get<any, { data: MessagePageVO }>('/chat/message/list', {
      params: {
        conversationId: params.conversationId,
        cursorId: params.cursorId ?? null,
        size: params.size ?? 20,
      },
    }),

  /**
   * 发送消息。
   */
  send: (data: SendChatMessageDTO) =>
    request.post<any, { data: MessageVO }>('/chat/message/send', data),

  /**
   * 导出会话聊天记录 TXT 文件。
   *
   * 注意：该接口返回的是文件流，不走统一 request 拦截器。
   */
  exportTxt: async (conversationId: number): Promise<Response> => {
    const token = localStorage.getItem('token');
    const resp = await fetch(`/api/chat/message/export/txt?conversationId=${conversationId}`, {
      method: 'GET',
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    return resp;
  },
};
