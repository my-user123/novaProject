import { useState, useRef } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authApi } from '../api/auth';
import { motion } from 'motion/react';

export function Register() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [code, setCode] = useState('');
  const [loading, setLoading] = useState(false);
  const [sending, setSending] = useState(false);
  const [countdown, setCountdown] = useState(0);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  const startCountdown = () => {
    setCountdown(120);
    timerRef.current = setInterval(() => {
      setCountdown(prev => {
        if (prev <= 1) { clearInterval(timerRef.current!); return 0; }
        return prev - 1;
      });
    }, 1000);
  };

  const handleSendCode = async () => {
    if (!email) { setError('请先填写邮箱'); return; }
    setSending(true);
    setError('');
    try {
      await authApi.sendCode(email);
      startCountdown();
    } catch (e: any) {
      setError(e.message || '发送失败，请稍后重试');
    } finally {
      setSending(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (password !== confirmPassword) { setError('两次密码不一致'); return; }
    setLoading(true);
    setError('');
    try {
      await authApi.register({ email, password, confirmPassword, code });
      // 注册成功，跳转到登录页
      navigate('/login');
    } catch (e: any) {
      setError(e.message || '注册失败，请检查信息后重试');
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
          <h1 className="font-serif text-3xl font-bold text-ink mb-2">加入 Nova</h1>
          <p className="text-sm text-ink-light">创建一个账号，开启您的阅读之旅。</p>
        </div>

        {error && (
          <div className="mb-4 px-4 py-3 bg-red-50 border border-red-100 rounded-xl text-sm text-red-600">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-5">
          <div>
            <label className="block text-sm font-medium text-ink mb-1.5">邮箱</label>
            <div className="flex gap-3">
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="flex-1 rounded-xl border border-black/10 px-4 py-3 text-ink focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent transition-colors"
                placeholder="your@email.com"
                required
              />
              <button
                type="button"
                onClick={handleSendCode}
                disabled={sending || countdown > 0}
                className="shrink-0 rounded-xl border border-black/10 px-4 py-3 text-sm font-medium text-ink hover:bg-black/5 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
              >
                {countdown > 0 ? `${countdown}s` : sending ? '...' : '发验证码'}
              </button>
            </div>
          </div>
          <div>
            <label className="block text-sm font-medium text-ink mb-1.5">邮箱验证码</label>
            <input
              type="text"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              className="w-full rounded-xl border border-black/10 px-4 py-3 text-ink focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent transition-colors"
              placeholder="6位验证码"
              maxLength={6}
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
              placeholder="设置一个安全的密码"
              required
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-ink mb-1.5">确认密码</label>
            <input
              type="password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="w-full rounded-xl border border-black/10 px-4 py-3 text-ink focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent transition-colors"
              placeholder="再次输入密码"
              required
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-full bg-accent px-4 py-3.5 text-sm font-medium text-white hover:bg-accent/90 transition-colors mt-6 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading ? '注册中...' : '注册账号'}
          </button>
        </form>

        <p className="mt-8 text-center text-sm text-ink-light">
          已有账号？ <Link to="/login" className="text-ink hover:underline font-medium">直接登录</Link>
        </p>
      </motion.div>
    </div>
  );
}
