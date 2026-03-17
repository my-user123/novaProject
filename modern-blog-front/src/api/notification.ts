import request from './request';
import { NotificationPage, NotificationReadDTO } from '../types';

export const notificationApi = {
  list: (params?: { pageNum?: number; pageSize?: number; unreadOnly?: boolean }) =>
    request.get<any, { data: NotificationPage }>('/notification/list', {
      params: {
        pageNum: params?.pageNum ?? 1,
        pageSize: params?.pageSize ?? 20,
        unreadOnly: params?.unreadOnly ?? false,
      },
    }),

  unreadCount: () => request.get<any, { data: number }>('/notification/unread-count'),

  read: (data: NotificationReadDTO) => request.post<any, any>('/notification/read', data),
};
