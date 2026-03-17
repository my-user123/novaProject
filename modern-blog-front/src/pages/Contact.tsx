import { motion } from 'motion/react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Mail, MessageSquare, Github, Send } from 'lucide-react';
import { useState } from 'react';

export function Contact() {
    const navigate = useNavigate();
    const [form, setForm] = useState({ name: '', email: '', subject: '', message: '' });
    const [sent, setSent] = useState(false);
    const [loading, setLoading] = useState(false);

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setLoading(true);
        // 模拟发送（实际接入邮件 API 时替换）
        setTimeout(() => {
            setLoading(false);
            setSent(true);
        }, 1200);
    };

    return (
        <div className="mx-auto max-w-4xl px-4 sm:px-6 lg:px-8 py-20">
            <button
                onClick={() => navigate(-1)}
                className="mb-12 flex items-center gap-2 text-sm font-medium text-ink-light hover:text-ink transition-colors"
            >
                <ArrowLeft className="w-4 h-4" /> 返回
            </button>

            <motion.div
                initial={{ opacity: 0, y: 20 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.6 }}
            >
                {/* 标题 */}
                <div className="mb-16 text-center">
                    <h1 className="font-serif text-5xl font-bold text-ink mb-4">联系我们</h1>
                    <p className="text-ink-light text-lg max-w-xl mx-auto leading-relaxed">
                        无论你有任何建议、合作意向，还是只是想打个招呼，我们都很乐意听到你的声音。
                    </p>
                </div>

                <div className="grid grid-cols-1 md:grid-cols-5 gap-12">
                    {/* 左侧：联系方式 */}
                    <div className="md:col-span-2 space-y-8">
                        <h2 className="font-serif text-2xl font-bold text-ink">联系方式</h2>

                        <div className="space-y-6">
                            <a
                                href="mailto:hello@nova.com"
                                className="flex items-start gap-4 group"
                            >
                                <div className="mt-0.5 flex h-10 w-10 flex-shrink-0 items-center justify-center rounded-full bg-black/5 group-hover:bg-ink group-hover:text-white transition-colors">
                                    <Mail className="h-4 w-4" />
                                </div>
                                <div>
                                    <p className="text-sm font-semibold text-ink">电子邮件</p>
                                    <p className="text-sm text-ink-light group-hover:text-ink transition-colors">hello@nova.com</p>
                                </div>
                            </a>

                            <a
                                href="#"
                                className="flex items-start gap-4 group"
                            >
                                <div className="mt-0.5 flex h-10 w-10 flex-shrink-0 items-center justify-center rounded-full bg-black/5 group-hover:bg-ink group-hover:text-white transition-colors">
                                    <MessageSquare className="h-4 w-4" />
                                </div>
                                <div>
                                    <p className="text-sm font-semibold text-ink">微信公众号</p>
                                    <p className="text-sm text-ink-light group-hover:text-ink transition-colors">@NovaBlog</p>
                                </div>
                            </a>

                            <a
                                href="https://github.com"
                                target="_blank"
                                rel="noreferrer"
                                className="flex items-start gap-4 group"
                            >
                                <div className="mt-0.5 flex h-10 w-10 flex-shrink-0 items-center justify-center rounded-full bg-black/5 group-hover:bg-ink group-hover:text-white transition-colors">
                                    <Github className="h-4 w-4" />
                                </div>
                                <div>
                                    <p className="text-sm font-semibold text-ink">GitHub</p>
                                    <p className="text-sm text-ink-light group-hover:text-ink transition-colors">github.com/nova</p>
                                </div>
                            </a>

                            <a
                                href="#"
                                className="flex items-start gap-4 group"
                            >
                                <div className="mt-0.5 flex h-10 w-10 flex-shrink-0 items-center justify-center rounded-full bg-black/5 group-hover:bg-ink group-hover:text-white transition-colors">
                                    <Send className="h-4 w-4" />
                                </div>
                                <div>
                                    <p className="text-sm font-semibold text-ink">Telegram</p>
                                    <p className="text-sm text-ink-light group-hover:text-ink transition-colors">@NovaTeam</p>
                                </div>
                            </a>
                        </div>

                        {/* 响应时间 */}
                        <div className="mt-10 rounded-2xl bg-black/[0.03] p-5">
                            <p className="text-xs font-semibold text-ink uppercase tracking-wider mb-2">平均响应时间</p>
                            <p className="text-2xl font-serif font-bold text-ink">24 小时</p>
                            <p className="text-xs text-ink-light mt-1">工作日 09:00 – 18:00</p>
                        </div>
                    </div>

                    {/* 右侧：表单 */}
                    <div className="md:col-span-3">
                        {sent ? (
                            <motion.div
                                initial={{ opacity: 0, scale: 0.95 }}
                                animate={{ opacity: 1, scale: 1 }}
                                className="flex h-full flex-col items-center justify-center text-center py-16"
                            >
                                <div className="mb-6 flex h-16 w-16 items-center justify-center rounded-full bg-ink text-white text-2xl">
                                    ✓
                                </div>
                                <h3 className="font-serif text-2xl font-bold text-ink mb-3">消息已发送！</h3>
                                <p className="text-ink-light">感谢你的联系，我们会尽快回复你。</p>
                            </motion.div>
                        ) : (
                            <form onSubmit={handleSubmit} className="space-y-5">
                                <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
                                    <div>
                                        <label className="block text-sm font-medium text-ink mb-1.5">姓名</label>
                                        <input
                                            type="text"
                                            required
                                            value={form.name}
                                            onChange={e => setForm(f => ({ ...f, name: e.target.value }))}
                                            placeholder="你的名字"
                                            className="w-full rounded-xl border border-black/10 bg-white px-4 py-3 text-sm text-ink placeholder:text-ink-light/60 focus:outline-none focus:ring-2 focus:ring-ink/20 focus:border-ink/30 transition-all"
                                        />
                                    </div>
                                    <div>
                                        <label className="block text-sm font-medium text-ink mb-1.5">邮箱</label>
                                        <input
                                            type="email"
                                            required
                                            value={form.email}
                                            onChange={e => setForm(f => ({ ...f, email: e.target.value }))}
                                            placeholder="your@email.com"
                                            className="w-full rounded-xl border border-black/10 bg-white px-4 py-3 text-sm text-ink placeholder:text-ink-light/60 focus:outline-none focus:ring-2 focus:ring-ink/20 focus:border-ink/30 transition-all"
                                        />
                                    </div>
                                </div>

                                <div>
                                    <label className="block text-sm font-medium text-ink mb-1.5">主题</label>
                                    <input
                                        type="text"
                                        required
                                        value={form.subject}
                                        onChange={e => setForm(f => ({ ...f, subject: e.target.value }))}
                                        placeholder="简要描述你的问题或想法"
                                        className="w-full rounded-xl border border-black/10 bg-white px-4 py-3 text-sm text-ink placeholder:text-ink-light/60 focus:outline-none focus:ring-2 focus:ring-ink/20 focus:border-ink/30 transition-all"
                                    />
                                </div>

                                <div>
                                    <label className="block text-sm font-medium text-ink mb-1.5">消息内容</label>
                                    <textarea
                                        required
                                        rows={6}
                                        value={form.message}
                                        onChange={e => setForm(f => ({ ...f, message: e.target.value }))}
                                        placeholder="在这里详细描述你的想法……"
                                        className="w-full rounded-xl border border-black/10 bg-white px-4 py-3 text-sm text-ink placeholder:text-ink-light/60 focus:outline-none focus:ring-2 focus:ring-ink/20 focus:border-ink/30 transition-all resize-none"
                                    />
                                </div>

                                <button
                                    type="submit"
                                    disabled={loading}
                                    className="w-full rounded-full bg-ink py-3.5 text-sm font-semibold text-white
                             hover:bg-ink/90 transition-all duration-200
                             disabled:opacity-60 disabled:cursor-not-allowed
                             flex items-center justify-center gap-2"
                                >
                                    {loading ? (
                                        <>
                                            <div className="h-4 w-4 animate-spin rounded-full border-2 border-white/30 border-t-white" />
                                            发送中…
                                        </>
                                    ) : (
                                        '发送消息 →'
                                    )}
                                </button>
                            </form>
                        )}
                    </div>
                </div>
            </motion.div>
        </div>
    );
}
