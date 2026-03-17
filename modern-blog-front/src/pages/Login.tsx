import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/auth';
import { motion } from 'motion/react';

export function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const { login } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    try {
      const res = await authApi.login({ email, password });
      login({
        id: res.data.userId,
        username: res.data.username,
        email: res.data.email,
        avatar: res.data.avatar || '',
        role: res.data.role,
        token: res.data.token,
        expiresAt: res.data.expiresAt || (Date.now() + 86400000),
      });
      navigate('/');
    } catch (e: any) {
      setError(e.message || '邮箱或密码错误，请重试');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-[75vh] flex items-center justify-center px-4 py-12">
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        className="w-full max-w-md bg-white p-8 sm:p-10 rounded-3xl shadow-sm border border-black/5"
      >
        <div className="text-center mb-8">
          <h1 className="font-serif text-3xl font-bold text-ink mb-2">欢迎回来</h1>
          <p className="text-sm text-ink-light">登录 Nova 以继续阅读、点赞和评论。</p>
        </div>

        {error && (
          <div className="mb-4 px-4 py-3 bg-red-50 border border-red-100 rounded-xl text-sm text-red-600">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-5">
          <div>
            <label className="block text-sm font-medium text-ink mb-1.5">邮箱</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-xl border border-black/10 px-4 py-3 text-ink focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent transition-colors"
              placeholder="your@email.com"
              required
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-ink mb-1.5">密码</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-xl border border-black/10 px-4 py-3 text-ink focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent transition-colors"
              placeholder="••••••••"
              required
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-full bg-ink px-4 py-3.5 text-sm font-medium text-white hover:bg-ink/90 transition-colors mt-4 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading ? '登录中...' : '登录'}
          </button>
        </form>

        <p className="mt-8 text-center text-sm text-ink-light">
          还没有账号？ <Link to="/register" className="text-accent hover:underline font-medium">立即注册</Link>
        </p>
      </motion.div>
    </div>
  );
}
