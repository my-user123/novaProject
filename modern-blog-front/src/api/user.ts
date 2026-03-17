import request from './request';
import { MyMutualFollowVO } from '../types';

export const userApi = {
    follow: (targetUserId: number) => request.post(`/user/follow/${targetUserId}`),
    unfollow: (targetUserId: number) => request.post(`/user/unfollow/${targetUserId}`),
    block: (targetUserId: number) => request.post(`/user/block/${targetUserId}`),
    unblock: (targetUserId: number) => request.post(`/user/unblock/${targetUserId}`),
    relation: (targetUserId: number) => request.get<{ isFollowing: boolean; isBlocked: boolean }>(`/user/relation/${targetUserId}`),
    getProfile: (userId: string | number, pageNum = 1, pageSize = 10) =>
        request.post<any, any>('/user/profile', {
            targetUserId: Number(userId),
            pageNum,
            pageSize,
        }),
    getMyProfile: (pageNum = 1, pageSize = 10) =>
        request.get<any>('/user/profile/me', { params: { pageNum, pageSize } }),
    mutualList: () => request.get<any, { data: MyMutualFollowVO[] }>('/user/mutual/list'),
};
