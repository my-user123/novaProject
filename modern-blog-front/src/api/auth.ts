import request from './request';

export interface LoginDTO { email: string; password: string; code?: string; }
export interface RegisterDTO { email: string; password: string; confirmPassword: string; code: string; }

export const authApi = {
    sendCode: (email: string) =>
        request.post('/auth/send-code', null, { params: { email } }),
    login: (data: LoginDTO) =>
        request.post<any, any>('/auth/login', data),
    register: (data: RegisterDTO) =>
        request.post<any, any>('/auth/register', data),
    logout: () =>
        request.post('/auth/logout'),
    checkEmail: (email: string) =>
        request.get('/auth/check-email', { params: { email } }),
};
