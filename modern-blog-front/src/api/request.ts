import axios from 'axios';

const request = axios.create({
    baseURL: '/api',
    timeout: 10000,
});

// 请求拦截：自动注入 Token
request.interceptors.request.use((config) => {
    const token = localStorage.getItem('token');
    if (token) {
        config.headers['Authorization'] = `Bearer ${token}`;
    }
    return config;
});

// 响应拦截：统一处理业务错误
request.interceptors.response.use(
    (res) => {
        // 无感刷新：捕获后端通过响应头下发的新 Token
        const newToken = res.headers['new-token'];
        if (newToken) {
            localStorage.setItem('token', newToken);
            // 同步更新 userInfo 中的 token，确保刷新页面后不会恢复旧 token
            try {
                const raw = localStorage.getItem('userInfo');
                if (raw) {
                    const info = JSON.parse(raw);
                    info.token = newToken;
                    localStorage.setItem('userInfo', JSON.stringify(info));
                }
            } catch { }
        }

        const data = res.data;
        if (data.code !== 200) {
            return Promise.reject(new Error(data.message || '请求失败'));
        }
        return data;
    },
    (err) => {
        if (err.response?.status === 401) {
            const tokenWasSent = !!localStorage.getItem('token');
            if (tokenWasSent) {
                // 带了 token 还是收到 401 → token 已过期或被后端撤销
                // 清除本地 auth 状态，跳转到登录页
                localStorage.removeItem('token');
                localStorage.removeItem('userInfo');
                window.location.href = '/login';
            }
            // 没带 token 的 401 = 正常的「需要登录才能访问」，不做特殊处理
        }
        // 优先取后端返回的 message 字段，否则降级到 Axios 默认错误描述
        const backendMsg = err.response?.data?.message;
        return Promise.reject(new Error(backendMsg || err.message || '网络错误'));
    }
);

export default request;
