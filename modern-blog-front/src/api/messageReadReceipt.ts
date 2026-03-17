import request from './request';

export const messageReadReceiptApi = {
  /**
   * 查询单聊会话中“对方”已读到的消息ID。
   */
  singlePeerLastRead: (conversationId: number) =>
    request.get<any, { data: number | null }>('/chat/read-receipt/single/peer-last-read', {
      params: { conversationId },
    }),
};

