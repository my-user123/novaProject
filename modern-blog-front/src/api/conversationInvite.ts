import request from './request';

export interface ConversationInviteVO {
  inviteId: number;
  conversationId: number;
  inviterId: number;
  inviterName: string;
  groupName: string;
  status: number;
  createTime?: string;
  expireTime?: string;
}

export const conversationInviteApi = {
  /**
   * 我的待处理群聊邀请列表。
   */
  myPending: () =>
    request.get<any, { data: ConversationInviteVO[] }>('/conversation/invite/my/pending'),

  /**
   * 接受群聊邀请。
   */
  accept: (inviteId: number) =>
    request.post<any, any>(`/conversation/invite/${inviteId}/accept`),

  /**
   * 拒绝群聊邀请。
   */
  reject: (inviteId: number) =>
    request.post<any, any>(`/conversation/invite/${inviteId}/reject`),
};
