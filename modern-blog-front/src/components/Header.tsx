import { Link, useNavigate } from 'react-router-dom';
import { Search, Menu, X, PenLine, ChevronDown, MessageSquare, Bell } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { Client, type IMessage } from '@stomp/stompjs';
import { useAuth } from '../context/AuthContext';
import { useCategories } from '../context/CategoryContext';
import { notificationApi } from '../api/notification';

export function Header() {
  const [isMenuOpen, setIsMenuOpen] = useState(false);
  const [notificationUnread, setNotificationUnread] = useState(0);
  const { categories } = useCategories();
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const stompClientRef = useRef<Client | null>(null);

  useEffect(() => {
    if (!user) {
      setNotificationUnread(0);
      return;
    }

    let cancelled = false;
    notificationApi.unreadCount().then(res => {
      if (!cancelled) {
        setNotificationUnread(res.data || 0);
      }
    }).catch(() => {
      if (!cancelled) {
        setNotificationUnread(0);
      }
    });

    return () => {
      cancelled = true;
    };
  }, [user]);

  useEffect(() => {
    // 跨页面同步未读数：消息页读通知后，头部小红点即时更新。
    const handler = (event: Event) => {
      const customEvent = event as CustomEvent<{ unread: number }>;
      const nextUnread = customEvent.detail?.unread;
      if (typeof nextUnread === 'number') {
        setNotificationUnread(Math.max(0, nextUnread));
      }
    };
    window.addEventListener('notification-unread-sync', handler as EventListener);
    return () => {
      window.removeEventListener('notification-unread-sync', handler as EventListener);
    };
  }, []);

  useEffect(() => {
    if (!user) return;

    const token = localStorage.getItem('token');
    if (!token) return;

    const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
    const brokerURL = `${scheme}://localhost:8080/ws?token=${encodeURIComponent(token)}`;

    const client = new Client({
      brokerURL,
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      debug: () => {
        // no-op
      },
    });

    client.onConnect = () => {
      client.subscribe('/user/queue/interaction-notifications', (message: IMessage) => {
        try {
          const payload = JSON.parse(message.body);
          const isRead = Boolean(payload?.isRead);
          if (!isRead) {
            setNotificationUnread(prev => prev + 1);
          }
        } catch {
          // no-op
        }
      });
    };

    client.activate();
    stompClientRef.current = client;

    return () => {
      stompClientRef.current = null;
      client.deactivate();
    };
  }, [user]);

  const handleLogout = () => {
    stompClientRef.current?.deactivate();
    stompClientRef.current = null;
    setNotificationUnread(0);
    logout();
    navigate('/');
  };

  return (
    <header className="sticky top-0 z-50 w-full border-b border-black/5 bg-paper/80 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
        <div className="flex items-center gap-8">
          <Link to="/" className="font-serif text-2xl font-bold tracking-tight text-ink">
            Nova.
          </Link>
          <nav className="hidden md:flex gap-6 items-center">
            <Link to="/" className="text-sm font-medium text-ink-light hover:text-ink transition-colors">首页</Link>

            {/* 分类下拉菜单 */}
            {categories.length > 0 && (
              <div className="relative group py-2">
                <button className="text-sm font-medium text-ink-light hover:text-ink transition-colors flex items-center gap-1">
                  探索 <ChevronDown className="w-4 h-4" />
                </button>
                <div className="absolute top-full left-1/2 -translate-x-1/2 mt-0 w-40 bg-white rounded-2xl shadow-lg border border-black/5 opacity-0 invisible group-hover:opacity-100 group-hover:visible transition-all translate-y-2 group-hover:translate-y-0 z-50 overflow-hidden">
                  <div className="p-2 flex flex-col gap-1">
                    {categories.map(cat => (
                      <Link
                        key={cat.id}
                        to={`/?categoryId=${cat.id}`}
                        className="px-4 py-2 text-sm text-ink-light hover:text-ink hover:bg-black/5 rounded-xl transition-colors"
                      >
                        {cat.name}
                      </Link>
                    ))}
                  </div>
                </div>
              </div>
            )}

            <Link to="/about" className="text-sm font-medium text-ink-light hover:text-ink transition-colors">关于</Link>
          </nav>
        </div>

        <div className="flex items-center gap-4">
          <div className="hidden md:flex items-center bg-black/5 rounded-full px-3 py-1.5 focus-within:bg-black/10 transition-colors">
            <Search className="h-4 w-4 text-ink-light flex-shrink-0" />
            <input
              type="text"
              placeholder="搜索文章..."
              className="bg-transparent text-sm text-ink placeholder:text-ink-light/50 outline-none ml-2 w-32 focus:w-48 transition-all"
              onKeyDown={(e) => {
                if (e.key === 'Enter' && e.currentTarget.value.trim()) {
                  navigate(`/?keyword=${encodeURIComponent(e.currentTarget.value.trim())}`);
                  e.currentTarget.value = '';
                }
              }}
            />
          </div>

          {user ? (
            <div className="hidden md:flex items-center gap-4 ml-2">
              <Link to="/write" className="flex items-center gap-1.5 text-sm font-medium text-ink-light hover:text-ink transition-colors">
                <PenLine className="w-4 h-4" /> 写文章
              </Link>
              <Link to="/messages" className="p-2 text-ink-light hover:text-ink transition-colors" aria-label="私信">
                <MessageSquare className="w-4 h-4" />
              </Link>
              <Link to="/notifications" className="p-2 text-ink-light hover:text-ink transition-colors" aria-label="通知">
                <span className="relative inline-flex">
                  <Bell className="w-4 h-4" />
                  {notificationUnread > 0 && (
                    <span className="absolute -right-2 -top-2 inline-flex min-w-4 items-center justify-center rounded-full bg-red-500 px-1 text-[10px] font-bold text-white">
                      {notificationUnread > 99 ? '99+' : notificationUnread}
                    </span>
                  )}
                </span>
              </Link>
              <Link to="/profile/me" className="flex items-center gap-2 hover:opacity-80 transition-opacity">
                {user.avatar
                  ? <img src={user.avatar} alt={user.username} className="w-8 h-8 rounded-full object-cover ring-2 ring-white" />
                  : (
                    <div className="w-8 h-8 rounded-full bg-gradient-to-br from-slate-200 to-slate-300 flex items-center justify-center text-xs font-semibold text-slate-600 ring-2 ring-white">
                      {user.username?.[0]?.toUpperCase()}
                    </div>
                  )
                }
              </Link>
              <button onClick={handleLogout} className="text-sm font-medium text-ink-light hover:text-ink transition-colors">退出</button>
            </div>
          ) : (
            <div className="hidden md:flex items-center gap-3 ml-2">
              <Link to="/login" className="text-sm font-medium text-ink hover:text-accent transition-colors">登录</Link>
              <Link to="/register" className="h-9 inline-flex items-center justify-center rounded-full bg-ink px-4 py-2 text-sm font-medium text-paper hover:bg-ink/90 transition-colors">
                注册
              </Link>
            </div>
          )}

          <button
            className="md:hidden p-2 text-ink-light hover:text-ink transition-colors"
            onClick={() => setIsMenuOpen(!isMenuOpen)}
            aria-label="Toggle menu"
          >
            {isMenuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {/* Mobile menu */}
      {isMenuOpen && (
        <div className="md:hidden border-t border-black/5 bg-paper px-4 py-4 space-y-4">
          <nav className="flex flex-col gap-4">
            <Link to="/" className="text-sm font-medium text-ink-light hover:text-ink transition-colors" onClick={() => setIsMenuOpen(false)}>首页</Link>
            {categories.map(cat => (
              <Link
                key={cat.id}
                to={`/?categoryId=${cat.id}`}
                className="text-sm font-medium text-ink-light hover:text-ink transition-colors pl-3 border-l-2 border-black/10"
                onClick={() => setIsMenuOpen(false)}
              >
                {cat.name}
              </Link>
            ))}
            <Link to="/about" className="text-sm font-medium text-ink-light hover:text-ink transition-colors" onClick={() => setIsMenuOpen(false)}>关于</Link>
            {user ? (
              <>
                <Link to="/write" className="text-sm font-medium text-ink-light hover:text-ink transition-colors" onClick={() => setIsMenuOpen(false)}>写文章</Link>
                <Link to="/messages" className="text-sm font-medium text-ink-light hover:text-ink transition-colors" onClick={() => setIsMenuOpen(false)}>
                  私信
                </Link>
                <Link to="/notifications" className="text-sm font-medium text-ink-light hover:text-ink transition-colors" onClick={() => setIsMenuOpen(false)}>
                  通知{notificationUnread > 0 ? `（${notificationUnread > 99 ? '99+' : notificationUnread}）` : ''}
                </Link>
                <Link to="/profile/me" className="text-sm font-medium text-ink-light hover:text-ink transition-colors" onClick={() => setIsMenuOpen(false)}>
                  个人主页（{user.username}）
                </Link>
                <button onClick={() => { handleLogout(); setIsMenuOpen(false); }} className="text-left text-sm font-medium text-ink-light hover:text-ink transition-colors">退出登录</button>
              </>
            ) : (
              <>
                <Link to="/login" className="text-sm font-medium text-ink-light hover:text-accent transition-colors" onClick={() => setIsMenuOpen(false)}>登录</Link>
                <Link to="/register" className="text-sm font-medium text-ink-light hover:text-ink transition-colors" onClick={() => setIsMenuOpen(false)}>注册</Link>
              </>
            )}
          </nav>
        </div>
      )}
    </header>
  );
}
