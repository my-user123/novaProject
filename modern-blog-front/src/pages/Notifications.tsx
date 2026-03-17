import { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Bell, CheckCheck, Clock3, Filter, MessageSquare, Users } from 'lucide-react';
import { Client, type IMessage } from '@stomp/stompjs';
import { useAuth } from '../context/AuthContext';
import { notificationApi } from '../api/notification';
import { conversationInviteApi, type ConversationInviteVO } from '../api/conversationInvite';
import { NotificationItem, WsArticleNotificationPayload, WsNotificationPayload } from '../types';

/**
 * 广播通知未读数变化，供 Header 小红点同步。
 */
function syncNotificationUnread(unread: number) {
  window.dispatchEvent(new CustomEvent('notification-unread-sync', {
    detail: { unread: Math.max(0, unread) },
  }));
}

/**
 * 根据通知类型生成展示文案。
 */
function getNotificationCopy(item: Pick<NotificationItem, 'type' | 'actorName' | 'title' | 'content'>) {
  const actor = item.actorName || '有人';

  if (item.title && item.content) {
    return { title: item.title, content: item.content };
  }

  switch (item.type) {
    case 'article_collect':
      return { title: `${actor} 收藏了你的文章`, content: `${actor} 收藏了你的文章` };
    case 'article_comment':
      return { title: `${actor} 评论了你的文章`, content: `${actor} 评论了你的文章` };
    case 'comment_reply':
      return { title: `${actor} 回复了你的评论`, content: `${actor} 回复了你的评论` };
    case 'invite_as_group':
    case 'create_group':
      return {
        title: item.title || `${actor} 邀请你加入群聊`,
        content: item.content || `${actor} 邀请你加入群聊`,
      };
    case 'article_like':
    default:
      return { title: `${actor} 赞了你的文章`, content: `${actor} 赞了你的文章` };
  }
}

/**
 * 格式化通知时间，提升列表可读性。
 */
function formatNotificationTime(time?: string) {
  if (!time) return '刚刚';
  const date = new Date(time);
  if (Number.isNaN(date.getTime())) return '刚刚';
  const now = Date.now();
  const diff = Math.max(0, now - date.getTime());
  const minute = 60 * 1000;
  const hour = 60 * minute;
  const day = 24 * hour;
  if (diff < minute) return '刚刚';
  if (diff < hour) return `${Math.floor(diff / minute)} 分钟前`;
  if (diff < day) return `${Math.floor(diff / hour)} 小时前`;
  if (diff < 3 * day) return `${Math.floor(diff / day)} 天前`;
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}

/**
 * 通知类型标签文案。
 */
function getNotificationTypeLabel(type: string) {
  switch (type) {
    case 'article_collect':
      return '收藏';
    case 'article_comment':
      return '评论';
    case 'comment_reply':
      return '回复';
    case 'invite_as_group':
    case 'create_group':
      return '群邀请';
    default:
      return '点赞';
  }
}

/**
 * 将 WebSocket 推送体统一转换为通知列表项。
 */
function toNotificationItem(payload: WsArticleNotificationPayload | WsNotificationPayload): NotificationItem {
  const incomingType = payload.type || 'article_like';
  const copy = getNotificationCopy({
    type: incomingType,
    actorName: payload.actorName,
    title: (payload as WsNotificationPayload).title,
    content: payload.content,
  });

  return {
    id: Number(payload.notificationId),
    type: incomingType,
    actorId: payload.actorId,
    actorName: payload.actorName,
    bizId: (payload as WsNotificationPayload).bizId ?? (payload as WsArticleNotificationPayload).articleId,
    title: copy.title,
    content: copy.content,
    isRead: payload.isRead ? 1 : 0,
    createTime: payload.createdAt || new Date().toISOString(),
  };
}

export function Notifications() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const stompClientRef = useRef<Client | null>(null);

  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [notificationUnread, setNotificationUnread] = useState(0);
  const [notificationLoading, setNotificationLoading] = useState(false);
  const [notificationError, setNotificationError] = useState('');
  const [showUnreadOnly, setShowUnreadOnly] = useState(false);

  const [pendingInvites, setPendingInvites] = useState<ConversationInviteVO[]>([]);
  const [inviteLoading, setInviteLoading] = useState(false);
  const [actionError, setActionError] = useState('');

  useEffect(() => {
    if (!user) {
      navigate('/login');
    }
  }, [user, navigate]);

  useEffect(() => {
    if (!user) return;

    let cancelled = false;
    const loadNotifications = async () => {
      setNotificationLoading(true);
      setNotificationError('');
      try {
        const [listRes, unreadRes] = await Promise.all([
          notificationApi.list({ pageNum: 1, pageSize: 30, unreadOnly: false }),
          notificationApi.unreadCount(),
        ]);
        if (cancelled) return;
        setNotifications(listRes.data.list || []);
        const unread = unreadRes.data || 0;
        setNotificationUnread(unread);
        syncNotificationUnread(unread);
      } catch (e: any) {
        if (!cancelled) {
          setNotifications([]);
          setNotificationUnread(0);
          syncNotificationUnread(0);
          setNotificationError(e?.message || '通知加载失败，请稍后重试');
        }
      } finally {
        if (!cancelled) {
          setNotificationLoading(false);
        }
      }
    };

    void loadNotifications();
    return () => {
      cancelled = true;
    };
  }, [user]);

  useEffect(() => {
    if (!user) return;

    let cancelled = false;
    const loadPendingInvites = async () => {
      try {
        setInviteLoading(true);
        const res = await conversationInviteApi.myPending();
        if (cancelled) return;
        setPendingInvites(res.data || []);
      } catch {
        if (!cancelled) {
          setPendingInvites([]);
        }
      } finally {
        if (!cancelled) {
          setInviteLoading(false);
        }
      }
    };

    void loadPendingInvites();
    return () => {
      cancelled = true;
    };
  }, [user]);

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
      // 仅订阅互动通知，通知中心不处理聊天消息流。
      client.subscribe('/user/queue/interaction-notifications', (message: IMessage) => {
        try {
          const payload = JSON.parse(message.body) as WsArticleNotificationPayload | WsNotificationPayload;
          const incoming = toNotificationItem(payload);
          setNotifications(prev => {
            if (prev.some(item => item.id === incoming.id)) {
              return prev;
            }
            return [incoming, ...prev];
          });
          if (!incoming.isRead) {
            setNotificationUnread(prev => {
              const next = prev + 1;
              syncNotificationUnread(next);
              return next;
            });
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

  /**
   * 标记单条通知已读，并同步 Header 红点。
   */
  const handleReadOneNotification = async (id: number) => {
    const target = notifications.find(item => item.id === id);
    if (!target || target.isRead === 1) return;

    try {
      await notificationApi.read({ readAll: false, notificationIds: [id] });
      setNotifications(prev => prev.map(item => item.id === id ? { ...item, isRead: 1 } : item));
      setNotificationUnread(prev => {
        const next = Math.max(0, prev - 1);
        syncNotificationUnread(next);
        return next;
      });
    } catch {
      // no-op
    }
  };

  /**
   * 全部通知置为已读，并以服务端返回结果为准刷新计数。
   */
  const handleReadAllNotifications = async () => {
    if (notificationUnread <= 0) return;
    try {
      await notificationApi.read({ readAll: true });
      setNotifications(prev => prev.map(item => ({ ...item, isRead: 1 })));
      const unreadRes = await notificationApi.unreadCount();
      const unread = unreadRes.data || 0;
      setNotificationUnread(unread);
      syncNotificationUnread(unread);
    } catch {
      // no-op
    }
  };

  /**
   * 处理群邀请：支持同意/拒绝，并刷新待处理列表。
   */
  const handleInviteAction = async (inviteId: number, action: 'accept' | 'reject') => {
    try {
      setActionError('');
      if (action === 'accept') {
        await conversationInviteApi.accept(inviteId);
      } else {
        await conversationInviteApi.reject(inviteId);
      }
      const inviteRes = await conversationInviteApi.myPending();
      setPendingInvites(inviteRes.data || []);
    } catch (e: any) {
      setActionError(e?.message || '处理邀请失败');
    }
  };

  /**
   * 通知展示列表：支持“仅看未读”筛选。
   */
  const visibleNotifications = useMemo(() => {
    if (!showUnreadOnly) return notifications;
    return notifications.filter(item => item.isRead === 0);
  }, [notifications, showUnreadOnly]);

  if (!user) return null;

  return (
    <div className="mx-auto max-w-5xl px-4 py-8 sm:px-6 lg:px-8">
      <div className="mb-6 overflow-hidden rounded-3xl border border-black/5 bg-gradient-to-br from-[#fffdf8] via-white to-[#f5f8ff] p-5 shadow-sm">
        <div className="flex items-start gap-3">
          <button
            onClick={() => navigate(-1)}
            className="-ml-1 rounded-full p-2 text-ink-light transition-colors hover:bg-black/5 hover:text-ink"
          >
            <ArrowLeft className="h-5 w-5" />
          </button>
          <div className="min-w-0 flex-1">
            <h1 className="font-serif text-2xl font-bold text-ink">通知中心</h1>
            <p className="mt-1 text-sm text-ink-light">群邀请、互动提醒会集中在这里处理。</p>
          </div>
          <button
            onClick={() => navigate('/messages')}
            className="rounded-full border border-black/10 bg-white px-3 py-1.5 text-xs font-semibold text-ink-light transition-colors hover:bg-black/5 hover:text-ink"
          >
            去私信
          </button>
        </div>

        <div className="mt-4 grid grid-cols-2 gap-2 sm:grid-cols-3">
          <div className="rounded-2xl border border-black/5 bg-white/80 px-3 py-2">
            <div className="flex items-center gap-1 text-[11px] text-ink-light">
              <Bell className="h-3.5 w-3.5" />
              未读互动
            </div>
            <p className="mt-1 text-lg font-bold text-ink">{notificationUnread}</p>
          </div>
          <div className="rounded-2xl border border-black/5 bg-white/80 px-3 py-2">
            <div className="flex items-center gap-1 text-[11px] text-ink-light">
              <Users className="h-3.5 w-3.5" />
              待处理邀请
            </div>
            <p className="mt-1 text-lg font-bold text-ink">{pendingInvites.length}</p>
          </div>
          <div className="rounded-2xl border border-black/5 bg-white/80 px-3 py-2">
            <div className="flex items-center gap-1 text-[11px] text-ink-light">
              <Clock3 className="h-3.5 w-3.5" />
              通知总数
            </div>
            <p className="mt-1 text-lg font-bold text-ink">{notifications.length}</p>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-5">
        <div className="lg:col-span-2">
          <div className="rounded-2xl border border-black/5 bg-white p-4 shadow-sm">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="text-sm font-semibold text-ink">待处理群聊邀请</h2>
              <span className="rounded-full bg-black/5 px-2 py-0.5 text-[11px] text-ink-light">
                {pendingInvites.length} 条
              </span>
            </div>
            {inviteLoading ? (
              <p className="text-xs text-ink-light">加载邀请中...</p>
            ) : pendingInvites.length === 0 ? (
              <div className="rounded-xl border border-dashed border-black/10 bg-black/[0.02] px-3 py-4 text-center text-xs text-ink-light">
                暂无待处理邀请
              </div>
            ) : (
              <div className="space-y-2">
                {pendingInvites.map(item => (
                  <div key={item.inviteId} className="rounded-xl border border-blue-100 bg-gradient-to-r from-blue-50/70 to-white px-3 py-3">
                    <p className="text-xs font-semibold text-ink">{item.inviterName} 邀请你加入「{item.groupName}」</p>
                    <p className="mt-1 text-[11px] text-ink-light">点击操作后会自动刷新该列表。</p>
                    <div className="mt-2 flex items-center gap-2">
                      <button
                        onClick={() => void handleInviteAction(item.inviteId, 'accept')}
                        className="rounded-full bg-ink px-3 py-1 text-[11px] font-medium text-white hover:bg-ink/90"
                      >
                        同意
                      </button>
                      <button
                        onClick={() => void handleInviteAction(item.inviteId, 'reject')}
                        className="rounded-full border border-black/10 px-3 py-1 text-[11px] font-medium text-ink-light hover:bg-black/5"
                      >
                        拒绝
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
            {actionError && (
              <p className="mt-2 text-xs text-red-600">{actionError}</p>
            )}
          </div>
        </div>

        <div className="lg:col-span-3">
          <div className="rounded-2xl border border-black/5 bg-white p-4 shadow-sm">
            <div className="mb-3 flex items-center justify-between">
              <div className="flex items-center gap-2">
                <MessageSquare className="h-4 w-4 text-ink-light" />
                <h2 className="text-sm font-semibold text-ink">互动通知</h2>
              </div>
              <div className="flex items-center gap-2">
                <button
                  onClick={() => setShowUnreadOnly(prev => !prev)}
                  className={`inline-flex items-center gap-1 rounded-full px-3 py-1 text-xs font-medium transition-colors ${
                    showUnreadOnly ? 'bg-ink text-white' : 'bg-black/5 text-ink-light hover:bg-black/10 hover:text-ink'
                  }`}
                >
                  <Filter className="h-3.5 w-3.5" />
                  仅未读
                </button>
                <button
                  onClick={handleReadAllNotifications}
                  disabled={notificationUnread <= 0}
                  className="inline-flex items-center gap-1 rounded-full bg-black/5 px-3 py-1 text-xs font-medium text-ink-light transition-colors hover:bg-black/10 hover:text-ink disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <CheckCheck className="h-3.5 w-3.5" />
                  全部已读
                </button>
              </div>
            </div>

            {notificationLoading ? (
              <p className="text-xs text-ink-light">加载通知中...</p>
            ) : notificationError ? (
              <div className="rounded-xl border border-red-200 bg-red-50 px-3 py-2">
                <p className="text-xs text-red-600">{notificationError}</p>
                <button
                  onClick={() => window.location.reload()}
                  className="mt-2 rounded-full bg-red-100 px-3 py-1 text-[11px] font-medium text-red-700 transition-colors hover:bg-red-200"
                >
                  重新加载页面
                </button>
              </div>
            ) : visibleNotifications.length === 0 ? (
              <div className="rounded-xl border border-dashed border-black/10 bg-black/[0.02] px-3 py-4 text-center text-xs text-ink-light">
                {showUnreadOnly ? '暂无未读通知' : '暂无通知'}
              </div>
            ) : (
              <div className="space-y-2">
                {visibleNotifications.map(item => {
                  const copy = getNotificationCopy(item);
                  const typeLabel = getNotificationTypeLabel(item.type);
                  return (
                    <button
                      key={item.id}
                      onClick={() => void handleReadOneNotification(item.id)}
                      className={`w-full rounded-xl border px-3 py-3 text-left transition-colors ${
                        item.isRead
                          ? 'border-black/5 bg-white hover:bg-black/[0.02]'
                          : 'border-red-200 bg-red-50/40 hover:bg-red-50/70'
                      }`}
                    >
                      <div className="flex items-start gap-3">
                        <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-black/5 text-xs font-bold text-ink">
                          {(item.actorName || '系').slice(0, 1)}
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center gap-2">
                            <span className="text-xs font-semibold text-ink">{copy.title}</span>
                            <span className="rounded-full bg-black/5 px-2 py-0.5 text-[10px] text-ink-light">{typeLabel}</span>
                            {item.isRead === 0 && <span className="h-2 w-2 rounded-full bg-red-500" />}
                          </div>
                          <p className="mt-1 line-clamp-2 text-[11px] text-ink-light">{copy.content}</p>
                          <p className="mt-1 text-[10px] text-ink-light/80">{formatNotificationTime(item.createTime)}</p>
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
