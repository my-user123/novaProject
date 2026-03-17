import request from './request';

export const categoryApi = {
    list: () => request.get<any, any>('/categories'),
};
