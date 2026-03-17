import request from './request';
import { ArticleCursorPage } from '../types';

export const articleApi = {
    // 游标分页查询全局文章列表（POST + JSON body）
    list: (params?: {
        searchText?: string;
        categoryId?: number | null;
        cursorScore?: number | null;
        cursorId?: number | null;
        size?: number;
    }) =>
        request.post<any, { data: ArticleCursorPage }>('/article/list', {
            searchText: params?.searchText ?? null,
            categoryId: params?.categoryId ?? null,
            cursorScore: params?.cursorScore ?? null,
            cursorId: params?.cursorId ?? null,
            size: params?.size ?? 10,
        }),

    // 文章详情（POST + JSON body，字段名匹配后端 ArticleDetailDTO）
    detail: (articleId: string | number) =>
        request.post<any, any>('/article/detail', { articleId: Number(articleId) }),

    create: (data: Record<string, any>) =>
        request.post<any, any>('/article', data),

    update: (id: string | number, data: Record<string, any>) =>
        request.put<any, any>(`/article/${id}`, data),

    delete: (id: string | number) =>
        request.delete(`/article/${id}`),

    // 点赞/取消点赞：action=1 点赞，action=0 取消
    toggleLike: (articleId: string | number, action: 0 | 1) =>
        request.post<any, any>('/article/like', { articleId: Number(articleId), action }),

    // 收藏/取消收藏：action=1 收藏，action=0 取消；folderId 可选
    collect: (articleId: string | number, action: 0 | 1, folderId?: number | null) =>
        request.post<any, any>('/article/collect', {
            articleId: Number(articleId),
            action,
            folderId: folderId ?? null,
        }),

    // 获取分享链接
    share: (articleId: string | number) =>
        request.get<any, any>(`/article/share/${articleId}`),

    // 我的草稿笱（必须登录）
    myDrafts: (params?: { pageNum?: number; pageSize?: number }) =>
        request.get<any, any>('/user/my/drafts', {
            params: { pageNum: params?.pageNum ?? 1, pageSize: params?.pageSize ?? 10 }
        }),

    // 我的私密作品（必须登录）
    myPrivate: (params?: { pageNum?: number; pageSize?: number }) =>
        request.get<any, any>('/user/my/private', {
            params: { pageNum: params?.pageNum ?? 1, pageSize: params?.pageSize ?? 10 }
        }),

    // 存草稿（POST /article/draft，所有字段可选）
    saveDraft: (data: Record<string, any>) =>
        request.post<any, any>('/article/draft', data),
};
