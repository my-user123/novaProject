import request from './request';

export interface WorkspaceDTO {
  name: string;
  description?: string;
  coverUrl?: string;
  isPublic: 0 | 1;
}

export const workspaceApi = {
  /** 我的专栏列表（需登录） */
  myList: () => request.get<any, any>('/workspace/my'),

  /** 某用户的公开专栏列表（公开接口） */
  userList: (userId: number | string) =>
    request.get<any, any>(`/workspace/user/${userId}`),

  /** 创建专栏 */
  create: (data: WorkspaceDTO) => request.post<any, any>('/workspace', data),

  /** 更新专栏 */
  update: (id: number | string, data: Partial<WorkspaceDTO>) =>
    request.put<any, any>(`/workspace/${id}`, data),

  /** 删除专栏 */
  delete: (id: number | string) => request.delete(`/workspace/${id}`),
};
