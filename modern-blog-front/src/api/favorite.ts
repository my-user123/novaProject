import request from './request';
import { FavoriteFolder } from '../types';

export const favoriteApi = {
  /** 获取当前用户的所有收藏夹 */
  myFolders: () => request.get<any, { data: FavoriteFolder[] }>('/favorite/folder/list'),

  /** 获取当前用户某个收藏夹下的文章列表 */
  folderArticles: (folderId: number) =>
    request.get<any, any>(`/favorite/item/folder/${folderId}/articles`),

  createFolder: (data: { name: string; description?: string; isPublic?: number }) =>
    request.post<any, { data: FavoriteFolder }>('/favorite/folder', {
      name: data.name,
      description: data.description ?? '',
      isPublic: data.isPublic ?? 0,
    }),

  assignArticle: (articleId: string | number, folderId: number) =>
    request.post<any, any>('/favorite/item/assign', {
      articleId: Number(articleId),
      folderId,
    }),
};
