import request from './request';

export const commentApi = {
    // 获取评论列表（POST + JSON body，匹配后端 CommentCursorSearchDTO）
    list: (articleId: string | number, size = 10, sortType = 0) =>
        request.post<any, any>('/comment/list', {
            articleId: Number(articleId),
            size,
            sortType,
        }),

    // 发表/回复评论（POST /comment/publish，匹配后端 CommentPublishDTO）
    publish: (data: {
        articleId: string | number;
        content: string;
        rootCommentId?: number | null;
        replyCommentId?: number | null;
        targetUserId?: number | null;
    }) =>
        request.post<any, any>('/comment/publish', {
            ...data,
            articleId: Number(data.articleId),
        }),

    // 点赞/取消点赞评论：action=1 点赞，action=0 取消
    toggleLike: (commentId: string | number, action: 0 | 1) =>
        request.post<any, any>('/comment/like', { commentId: Number(commentId), action }),

    listReplies: (rootId: string | number, current = 1, size = 10) =>
        request.get<any, any>('/comment/sub', {
            params: {
                rootId: Number(rootId),
                current,
                size,
            },
        }),

    delete: (commentId: string | number) =>
        request.delete(`/comment/${commentId}`),
};
