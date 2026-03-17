import { Link, useLocation } from 'react-router-dom';
import { MessageCircle, Send, Github } from 'lucide-react';

export function Footer() {
  const location = useLocation();

  // 判断是否为需要极简页脚的页面（文章详情页、登录、注册、个人主页）
  const isMinimal = location.pathname.startsWith('/post/') ||
    location.pathname === '/login' ||
    location.pathname === '/register' ||
    location.pathname === '/write' ||
    location.pathname.startsWith('/profile');

  if (isMinimal) {
    return (
      <footer className="border-t border-black/5 bg-paper py-6 mt-auto">
        <div className="mx-auto max-w-7xl px-4 text-center">
          <p className="text-xs text-ink-light">
            &copy; {new Date().getFullYear()} Nova Blog. 保留所有权利。
          </p>
        </div>
      </footer>
    );
  }

  return (
    <footer className="border-t border-black/5 bg-paper py-8 mt-auto">
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
          <div className="col-span-1 md:col-span-2">
            <Link to="/" className="font-serif text-2xl font-bold tracking-tight text-ink">
              Nova.
            </Link>
            <p className="mt-4 text-sm text-ink-light max-w-xs">
              一个探索设计、科技与极简生活艺术的现代博客。
            </p>
            <div className="mt-6 flex gap-4">
              <a href="#" title="微信" className="text-ink-light hover:text-ink transition-colors">
                <span className="sr-only">WeChat</span>
                <MessageCircle className="h-5 w-5" />
              </a>
              <a href="#" title="QQ" className="text-ink-light hover:text-ink transition-colors">
                <span className="sr-only">QQ</span>
                <Send className="h-5 w-5" />
              </a>
              <a href="#" title="GitHub" className="text-ink-light hover:text-ink transition-colors">
                <span className="sr-only">GitHub</span>
                <Github className="h-5 w-5" />
              </a>
            </div>
          </div>

          <div>
            <h3 className="text-sm font-semibold text-ink uppercase tracking-wider">关于我们</h3>
            <ul className="mt-4 space-y-3">
              <li><Link to="/about" className="text-sm text-ink-light hover:text-ink transition-colors">关于 Nova</Link></li>
              <li><Link to="/contact" className="text-sm text-ink-light hover:text-ink transition-colors">联系我们</Link></li>
            </ul>
          </div>
        </div>

        <div className="mt-8 pt-6 border-t border-black/5 flex items-center justify-between gap-4 text-sm text-ink-light flex-wrap">
          <span className="font-serif font-bold text-ink">Nova.</span>
          <span>© {new Date().getFullYear()} 保留所有权利。为现代读者倾心设计 <span className="text-accent">♥</span></span>
        </div>
      </div>
    </footer>
  );
}
