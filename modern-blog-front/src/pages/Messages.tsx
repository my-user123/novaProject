import { useState, useEffect, useMemo, useRef } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { motion, AnimatePresence } from 'motion/react';
import { ArrowLeft, Send, Search, MessageSquare, Download } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { Client, type IMessage } from '@stomp/stompjs';
import { conversationApi, type ConversationListItemVO } from '../api/conversation';
import { chatMessageApi, type MessageVO } from '../api/chatMessage';
import { messageReadReceiptApi } from '../api/messageReadReceipt';
import { userApi } from '../api/user';
import {
  MyMutualFollowVO,
  WsChatMessagePayload,
} from '../types';

interface Message {
  id: number;
  senderId: number;
  content: string;
  time: string;
  status: number;
  clientMsgId?: string;
}

interface Conversation {
  id: number;
  conversationId: number | null;
  userId: number | null;
  username: string;
  avatar?: string;
  isGroup: boolean;
  lastMessage: string;
  lastTime: string;
  unread: number;
  messages: Message[];
  nextCursor: number | null;
  hasMore: boolean;
  initialized: boolean;
  loadingMessages: boolean;
}

function AvatarPlaceholder({ name, size = 40 }: { name?: string; size?: number }) {
  return (
    <div
      className="rounded-full bg-gradient-to-br from-slate-200 to-slate-300 flex items-center justify-center font-semibold text-slate-600 flex-shrink-0"
      style={{ width: size, height: size, fontSize: size * 0.36 }}
    >
      {name?.[0]?.toUpperCase() || '?'}
    </div>
  );
}

/**
 * 会话列表时间格式化。
 */
function formatConversationTime(time?: string): string {
  if (!time) return '';
  const date = new Date(time);
  if (Number.isNaN(date.getTime())) return '';

  const now = new Date();
  const sameDay = date.toDateString() === now.toDateString();
  if (sameDay) {
    return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
  }

  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  if (date.toDateString() === yesterday.toDateString()) {
    return '昨天';
  }

  return date.toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit' });
}

/**
 * 消息时间格式化。
 */
function formatMessageTime(time?: string): string {
  if (!time) return '';
  const date = new Date(time);
  if (Number.isNaN(date.getTime())) return '';
  return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
}

/**
 * 生成客户端消息幂等ID。
 */
function genClientMsgId(): string {
  return `web-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

/**
 * 将后端会话列表项映射为前端会话模型。
 */
function mapConversationItem(item: ConversationListItemVO): Conversation {
  const isGroup = Number(item.conversationType) === 2;
  return {
    id: Number(item.conversationId),
    conversationId: Number(item.conversationId),
    userId: isGroup ? null : (item.targetUserId ?? null),
    username: item.title || (isGroup ? '群聊' : '未知用户'),
    avatar: item.avatar,
    isGroup,
    lastMessage: item.lastMessage || '',
    lastTime: formatConversationTime(item.lastMessageTime),
    unread: item.unreadCount || 0,
    messages: [],
    nextCursor: null,
    hasMore: false,
    initialized: false,
    loadingMessages: false,
  };
}

/**
 * 将后端消息映射为前端消息模型。
 */
function mapMessage(item: MessageVO): Message {
  return {
    id: Number(item.id),
    senderId: Number(item.senderId),
    content: item.content,
    time: formatMessageTime(item.sendTime),
    status: Number(item.status ?? 0),
    clientMsgId: item.clientMsgId,
  };
}

/**
 * 统一消息展示内容：撤回消息显示占位文案。
 */
function resolveMessageContent(content: string, status: number, senderId: number, currentUserId: number): string {
  if (status !== 1) {
    return content;
  }
  return senderId === currentUserId ? '你撤回了一条消息' : '对方撤回了一条消息';
}

/**
 * 将聊天 WebSocket 推送映射为前端消息模型。
 */
function mapWsChatMessage(payload: WsChatMessagePayload, currentUserId: number): Message {
  const senderId = Number(payload.senderId);
  const status = Number(payload.status ?? 0);
  return {
    id: Number(payload.id),
    senderId,
    content: resolveMessageContent(payload.content || '', status, senderId, currentUserId),
    time: formatMessageTime(payload.sendTime),
    status,
    clientMsgId: payload.clientMsgId,
  };
}

/**
 * 从响应头中解析下载文件名。
 */
function parseDownloadFileName(contentDisposition: string | null): string | null {
  if (!contentDisposition) return null;

  const utf8Match = contentDisposition.match(/filename\*=UTF-8''([^;]+)/i);
  if (utf8Match?.[1]) {
    try {
      return decodeURIComponent(utf8Match[1]);
    } catch {
      // no-op
    }
  }

  const filenameMatch = contentDisposition.match(/filename=\"?([^\";]+)\"?/i);
  if (filenameMatch?.[1]) {
    return filenameMatch[1];
  }
  return null;
}

export function Messages() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const targetUserId = searchParams.get('user');

  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [activeId, setActiveId] = useState<number | null>(null);
  const [inputText, setInputText] = useState('');
  const [searchText, setSearchText] = useState('');

  const [groupModalOpen, setGroupModalOpen] = useState(false);
  const [groupTitle, setGroupTitle] = useState('');
  const [mutualUsers, setMutualUsers] = useState<MyMutualFollowVO[]>([]);
  const [selectedInviteeIds, setSelectedInviteeIds] = useState<number[]>([]);
  const [groupSubmitting, setGroupSubmitting] = useState(false);
  const [groupError, setGroupError] = useState('');
  const [chatError, setChatError] = useState('');
  const [exportingTxt, setExportingTxt] = useState(false);
  const [isSending, setIsSending] = useState(false);
  const [singlePeerLastReadMessageId, setSinglePeerLastReadMessageId] = useState<number | null>(null);

  const messagesEndRef = useRef<HTMLDivElement>(null);
  const stompClientRef = useRef<Client | null>(null);
  const activeIdRef = useRef<number | null>(null);
  const sendingRef = useRef(false);

  const activeConv = conversations.find(c => c.id === activeId) ?? null;

  useEffect(() => {
    // 维护当前激活会话引用，供 WebSocket 回调读取最新值。
    activeIdRef.current = activeId;
  }, [activeId]);

  /**
   * 静默回写会话已读，不阻断当前交互流程。
   */
  const markConversationReadSilently = async (conversationId: number) => {
    try {
      await conversationApi.markRead(conversationId);
    } catch {
      // no-op
    }
  };

  /**
   * 会话头像加载失败时，回退到前端占位头像，避免破图图标。
   */
  const handleConversationAvatarError = (conversationId: number) => {
    setConversations(prev => prev.map(item =>
      item.id === conversationId || Number(item.conversationId) === Number(conversationId)
        ? { ...item, avatar: undefined }
        : item
    ));
  };

  /**
   * 拉取单聊“对方已读指针”，用于消息下方“已读”标记。
   */
  const refreshSinglePeerReadPointerSilently = async (conversationId: number) => {
    try {
      const res = await messageReadReceiptApi.singlePeerLastRead(conversationId);
      setSinglePeerLastReadMessageId(res.data == null ? null : Number(res.data));
    } catch {
      // no-op
    }
  };

  useEffect(() => {
    if (!user) {
      navigate('/login');
    }
  }, [user, navigate]);

  useEffect(() => {
    if (!messagesEndRef.current) return;
    messagesEndRef.current.scrollIntoView({ behavior: 'auto', block: 'end' });
  }, [activeId, conversations]);

  useEffect(() => {
    if (!user) return;

    let cancelled = false;

    const loadConversations = async () => {
      try {
        setChatError('');
        const res = await conversationApi.myList();
        if (cancelled) return;

        let nextList = (res.data || []).map(mapConversationItem);
        let nextActiveId: number | null = nextList[0]?.id ?? null;

        // 处理 ?user= 跳转场景：优先打开与目标用户的单聊。
        if (targetUserId) {
          const tid = Number(targetUserId);
          if (!Number.isNaN(tid) && tid !== Number(user.id)) {
            const exists = nextList.find(item => item.userId === tid && !item.isGroup);
            if (exists) {
              nextActiveId = exists.id;
            } else {
              const openRes = await conversationApi.openSingle({ targetUserId: tid });
              if (cancelled) return;
              const openedId = openRes.data?.conversationId;

              if (openedId) {
                const opened = nextList.find(item => item.conversationId === Number(openedId));
                if (opened) {
                  nextActiveId = opened.id;
                } else {
                  let profileName = `用户 ${tid}`;
                  let profileAvatar: string | undefined;
                  try {
                    const profileRes = await userApi.getProfile(tid, 1, 1);
                    profileName = profileRes.data?.username || profileName;
                    profileAvatar = profileRes.data?.avatar;
                  } catch {
                    // no-op
                  }
                  const created: Conversation = {
                    id: Number(openedId),
                    conversationId: Number(openedId),
                    userId: tid,
                    username: profileName,
                    avatar: profileAvatar,
                    isGroup: false,
                    lastMessage: '',
                    lastTime: '',
                    unread: 0,
                    messages: [],
                    nextCursor: null,
                    hasMore: false,
                    initialized: false,
                    loadingMessages: false,
                  };
                  nextList = [created, ...nextList];
                  nextActiveId = created.id;
                }
              } else {
                // 尚无历史会话，先创建一个本地临时会话，首条发送时由后端落库。
                let profileName = `用户 ${tid}`;
                let profileAvatar: string | undefined;
                try {
                  // 补拉目标用户资料，避免显示“用户1”这类占位文案。
                  const profileRes = await userApi.getProfile(tid, 1, 1);
                  profileName = profileRes.data?.username || profileName;
                  profileAvatar = profileRes.data?.avatar;
                } catch {
                  // no-op
                }
                const tempId = -Math.abs(tid);
                const temp: Conversation = {
                  id: tempId,
                  conversationId: null,
                  userId: tid,
                  username: profileName,
                  avatar: profileAvatar,
                  isGroup: false,
                  lastMessage: '',
                  lastTime: '',
                  unread: 0,
                  messages: [],
                  nextCursor: null,
                  hasMore: false,
                  initialized: true,
                  loadingMessages: false,
                };
                nextList = [temp, ...nextList];
                nextActiveId = tempId;
              }
            }
          }
        }

        setConversations(nextList);
        setActiveId(nextActiveId);
      } catch (e: any) {
        if (!cancelled) {
          setConversations([]);
          setActiveId(null);
          setChatError(e?.message || '会话加载失败');
        }
      }
    };

    void loadConversations();

    return () => {
      cancelled = true;
    };
  }, [user, targetUserId]);

  useEffect(() => {
    if (!user || activeId == null) return;
    const current = conversations.find(item => item.id === activeId);
    if (!current || current.initialized || current.loadingMessages) return;

    const loadFirstPage = async () => {
      if (!current.conversationId) {
        setConversations(prev => prev.map(item => item.id === current.id ? {
          ...item,
          initialized: true,
          hasMore: false,
          nextCursor: null,
          unread: 0,
        } : item));
        return;
      }

      setConversations(prev => prev.map(item => item.id === current.id ? { ...item, loadingMessages: true } : item));
      try {
        const res = await chatMessageApi.list({
          conversationId: current.conversationId,
          cursorId: null,
          size: 20,
        });
        const page = res.data;
        const records = (page?.records || []).map(mapMessage);

        setConversations(prev => prev.map(item => item.id === current.id ? {
          ...item,
          messages: records,
          nextCursor: page?.nextCursor ?? null,
          hasMore: Boolean(page?.hasMore),
          initialized: true,
          loadingMessages: false,
          unread: 0,
          lastMessage: records.length > 0 ? records[records.length - 1].content : item.lastMessage,
          lastTime: records.length > 0 ? records[records.length - 1].time : item.lastTime,
        } : item));
      } catch (e: any) {
        setConversations(prev => prev.map(item => item.id === current.id ? { ...item, loadingMessages: false } : item));
        setChatError(e?.message || '消息加载失败');
      }
    };

    void loadFirstPage();
  }, [activeId, conversations, user]);

  useEffect(() => {
    if (!user || !groupModalOpen) return;

    let cancelled = false;
    setGroupError('');

    userApi.mutualList().then(res => {
      if (cancelled) return;
      setMutualUsers(res.data || []);
    }).catch((e: any) => {
      if (cancelled) return;
      setMutualUsers([]);
      setGroupError(e?.message || '互关列表加载失败');
    });

    return () => {
      cancelled = true;
    };
  }, [user, groupModalOpen]);

  useEffect(() => {
    // 仅单聊展示“已读”标记；群聊或无会话时清空。
    if (!activeConv || !activeConv.conversationId || activeConv.isGroup) {
      setSinglePeerLastReadMessageId(null);
      return;
    }

    let cancelled = false;
    const loadPeerPointer = async () => {
      try {
        const res = await messageReadReceiptApi.singlePeerLastRead(Number(activeConv.conversationId));
        if (cancelled) return;
        setSinglePeerLastReadMessageId(res.data == null ? null : Number(res.data));
      } catch {
        // no-op
      }
    };

    // 首次进入会话立即拉取，再做轻量轮询，尽量接近实时已读反馈。
    void loadPeerPointer();
    const timer = window.setInterval(() => {
      void loadPeerPointer();
    }, 3000);

    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, [activeConv?.conversationId, activeConv?.isGroup]);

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
      // 订阅聊天消息队列：收到消息后直接更新会话与消息流，避免依赖页面刷新。
      client.subscribe('/user/queue/chat-messages', (message: IMessage) => {
        try {
          const payload = JSON.parse(message.body) as WsChatMessagePayload;
          const conversationId = Number(payload.conversationId);
          const currentUserId = Number(user.id);
          if (!conversationId || Number.isNaN(conversationId)) {
            return;
          }

          const incomingMsg = mapWsChatMessage(payload, currentUserId);
          if (!incomingMsg.id || Number.isNaN(incomingMsg.id)) {
            return;
          }

          let needRefreshConversationMeta = false;
          let needMarkRead = false;
          setConversations(prev => {
            const targetIndex = prev.findIndex(item =>
              Number(item.conversationId) === conversationId || Number(item.id) === conversationId
            );
            const fromOther = Number(incomingMsg.senderId) !== currentUserId;

            // 若本地会话不存在，先插入占位会话，随后再刷新会话列表补齐昵称/头像等信息。
            if (targetIndex < 0) {
              needRefreshConversationMeta = true;
              const activeMatched = activeIdRef.current === conversationId;
              if (fromOther && activeMatched) {
                needMarkRead = true;
              }
              const fallback: Conversation = {
                id: conversationId,
                conversationId,
                userId: fromOther ? incomingMsg.senderId : null,
                username: fromOther ? `用户 ${incomingMsg.senderId}` : '新会话',
                avatar: undefined,
                isGroup: false,
                lastMessage: incomingMsg.content,
                lastTime: incomingMsg.time,
                unread: fromOther && !activeMatched ? 1 : 0,
                messages: [incomingMsg],
                nextCursor: null,
                hasMore: true,
                initialized: true,
                loadingMessages: false,
              };
              return [fallback, ...prev];
            }

            const current = prev[targetIndex];
            const existed = current.messages.some(m =>
              m.id === incomingMsg.id
              || (incomingMsg.clientMsgId != null && m.clientMsgId === incomingMsg.clientMsgId)
            );
            const isActive = activeIdRef.current === current.id;

            // 同一条消息可能由“发送接口返回 + WebSocket推送”各到一次，这里按消息ID去重。
            const nextMessages = existed ? current.messages : [...current.messages, incomingMsg];
            let nextUnread = current.unread;
            if (fromOther) {
              nextUnread = isActive ? 0 : (existed ? current.unread : current.unread + 1);
              if (isActive) {
                needMarkRead = true;
              }
            }

            const updated: Conversation = {
              ...current,
              id: conversationId,
              conversationId,
              messages: nextMessages,
              lastMessage: incomingMsg.content,
              lastTime: incomingMsg.time,
              unread: nextUnread,
              initialized: true,
            };

            const others = prev.filter((_, index) => index !== targetIndex);
            return [updated, ...others];
          });

          // 活动会话收到对方新消息时，回写已读，避免后端 unread_count 积压。
          if (needMarkRead) {
            void markConversationReadSilently(conversationId);
          }

          if (needRefreshConversationMeta) {
            void conversationApi.myList().then(res => {
              const latest = (res.data || []).map(mapConversationItem);
              setConversations(prev => {
                const tempConversations = prev.filter(item => item.conversationId == null);
                const merged = latest.map(item => {
                  const local = prev.find(p => Number(p.conversationId) === Number(item.conversationId));
                  if (!local) {
                    return item;
                  }
                  return {
                    ...item,
                    messages: local.messages,
                    nextCursor: local.nextCursor,
                    hasMore: local.hasMore,
                    initialized: local.initialized,
                    loadingMessages: local.loadingMessages,
                  };
                });
                return [...merged, ...tempConversations];
              });
            }).catch(() => {
              // no-op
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

  const filteredConvs = conversations.filter(c =>
    c.username.toLowerCase().includes(searchText.toLowerCase()) ||
    c.lastMessage.includes(searchText)
  );

  /**
   * 选择会话。
   */
  const handleSelectConv = (id: number) => {
    setActiveId(id);
    setChatError('');
    setConversations(prev => prev.map(c => c.id === id ? { ...c, unread: 0 } : c));
    const target = conversations.find(item => item.id === id);
    if (target?.conversationId) {
      void markConversationReadSilently(Number(target.conversationId));
    }
  };

  /**
   * 上拉加载更早消息。
   */
  const handleLoadMore = async () => {
    if (!activeConv || !activeConv.conversationId || !activeConv.hasMore || activeConv.loadingMessages) return;

    setConversations(prev => prev.map(item => item.id === activeConv.id ? { ...item, loadingMessages: true } : item));
    try {
      const res = await chatMessageApi.list({
        conversationId: activeConv.conversationId,
        cursorId: activeConv.nextCursor,
        size: 20,
      });
      const page = res.data;
      const records = (page?.records || []).map(mapMessage);

      setConversations(prev => prev.map(item => {
        if (item.id !== activeConv.id) return item;

        const existingIds = new Set(item.messages.map(m => m.id));
        const mergedOlder = records.filter(m => !existingIds.has(m.id));

        return {
          ...item,
          messages: [...mergedOlder, ...item.messages],
          nextCursor: page?.nextCursor ?? null,
          hasMore: Boolean(page?.hasMore),
          loadingMessages: false,
        };
      }));
    } catch (e: any) {
      setConversations(prev => prev.map(item => item.id === activeConv.id ? { ...item, loadingMessages: false } : item));
      setChatError(e?.message || '历史消息加载失败');
    }
  };

  /**
   * 发送消息。
   */
  const handleSend = async () => {
    if (!inputText.trim() || !activeConv || !user || sendingRef.current) return;

    const text = inputText.trim();
    const clientMsgId = genClientMsgId();
    setInputText('');
    setChatError('');
    sendingRef.current = true;
    setIsSending(true);

    try {
      const res = await chatMessageApi.send({
        conversationId: activeConv.conversationId,
        targetUserId: activeConv.conversationId ? null : activeConv.userId,
        messageType: 'text',
        content: text,
        clientMsgId,
      });

      const sent = mapMessage(res.data);
      const backendConversationId = Number(res.data.conversationId);

      setConversations(prev => {
        const current = prev.find(item => item.id === activeConv.id);
        if (!current) return prev;

        // 防重：若 WebSocket 已先到，发送回包阶段不再重复追加同一条消息。
        const exists = current.messages.some(item =>
          item.id === sent.id
          || (sent.clientMsgId != null && item.clientMsgId === sent.clientMsgId)
        );

        const updatedCurrent: Conversation = {
          ...current,
          id: backendConversationId,
          conversationId: backendConversationId,
          messages: exists ? current.messages : [...current.messages, sent],
          lastMessage: sent.content,
          lastTime: sent.time,
          unread: 0,
          initialized: true,
        };

        const others = prev.filter(item => item.id !== current.id && item.id !== backendConversationId);
        return [updatedCurrent, ...others];
      });

      setActiveId(backendConversationId);
      // 发送成功后补拉一次读指针，减少“已读”状态感知延迟。
      if (!activeConv.isGroup) {
        void refreshSinglePeerReadPointerSilently(backendConversationId);
      }
    } catch (e: any) {
      setInputText(text);
      setChatError(e?.message || '发送失败，请稍后重试');
    } finally {
      sendingRef.current = false;
      setIsSending(false);
    }
  };

  /**
   * 切换勾选建群邀请成员。
   */
  const toggleInvitee = (userId: number) => {
    setSelectedInviteeIds(prev => prev.includes(userId)
      ? prev.filter(id => id !== userId)
      : [...prev, userId]);
  };

  /**
   * 提交创建群聊。
   */
  const handleCreateGroup = async () => {
    if (!groupTitle.trim()) {
      setGroupError('请输入群聊名称');
      return;
    }
    if (selectedInviteeIds.length === 0) {
      setGroupError('请至少选择一位互关用户');
      return;
    }

    try {
      setGroupSubmitting(true);
      setGroupError('');
      await conversationApi.createGroup({
        title: groupTitle.trim(),
        memberIds: selectedInviteeIds,
      });
      setGroupModalOpen(false);
      setGroupTitle('');
      setSelectedInviteeIds([]);
      setMutualUsers([]);
    } catch (e: any) {
      setGroupError(e?.message || '创建群聊失败');
    } finally {
      setGroupSubmitting(false);
    }
  };

  /**
   * 导出当前会话聊天记录为 TXT 文件。
   */
  const handleExportTxt = async () => {
    if (!activeConv?.conversationId || exportingTxt) return;

    try {
      setExportingTxt(true);
      setChatError('');

      const response = await chatMessageApi.exportTxt(Number(activeConv.conversationId));
      if (!response.ok) {
        // 导出接口返回失败时，尝试读取后端 JSON 错误信息。
        let errorMsg = '导出失败，请稍后重试';
        try {
          const errJson = await response.json();
          errorMsg = errJson?.message || errorMsg;
        } catch {
          // no-op
        }
        throw new Error(errorMsg);
      }

      const blob = await response.blob();
      const contentDisposition = response.headers.get('Content-Disposition');
      const fileName = parseDownloadFileName(contentDisposition)
        || `conversation_${activeConv.conversationId}.txt`;

      const objectUrl = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = objectUrl;
      link.download = fileName;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      window.URL.revokeObjectURL(objectUrl);
    } catch (e: any) {
      setChatError(e?.message || '导出失败，请稍后重试');
    } finally {
      setExportingTxt(false);
    }
  };

  /**
   * 当前会话里“最后一条被对方读到的我方消息ID”。
   * 只标记这一条，避免历史消息全部出现“已读”。
   */
  const latestReadMyMessageId = useMemo(() => {
    if (!user || !activeConv || activeConv.isGroup || singlePeerLastReadMessageId == null) {
      return null;
    }
    const currentUserId = Number(user.id);
    let latest: number | null = null;
    for (const item of activeConv.messages) {
      // 仅对正常消息显示“已读”。
      if (Number(item.senderId) !== currentUserId || Number(item.status) !== 0) {
        continue;
      }
      if (Number(item.id) <= Number(singlePeerLastReadMessageId)) {
        latest = Number(item.id);
      }
    }
    return latest;
  }, [activeConv, singlePeerLastReadMessageId, user?.id]);

  if (!user) return null;

  return (
    <div className="mx-auto max-w-5xl px-4 sm:px-6 lg:px-8 py-8">
      <div className="flex items-center gap-3 mb-6">
        <button
          onClick={() => navigate(-1)}
          className="p-2 -ml-2 rounded-full hover:bg-black/5 transition-colors text-ink-light hover:text-ink"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
        <h1 className="font-serif text-2xl font-bold text-ink">私信</h1>
        <button
          onClick={() => {
            setGroupModalOpen(true);
            setGroupError('');
          }}
          className="ml-auto rounded-full bg-ink px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-ink/90"
        >
          新建群聊
        </button>
      </div>

      <div className="flex h-[72vh] overflow-hidden rounded-3xl border border-black/5 shadow-sm bg-white">
        <div className="w-72 flex-shrink-0 border-r border-black/5 flex flex-col">
          <div className="p-4 border-b border-black/5">
            <div className="flex items-center gap-2 bg-black/4 rounded-xl px-3 py-2">
              <Search className="w-4 h-4 text-ink-light flex-shrink-0" />
              <input
                type="text"
                value={searchText}
                onChange={e => setSearchText(e.target.value)}
                placeholder="搜索..."
                className="flex-1 bg-transparent text-sm text-ink placeholder:text-ink-light/50 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex-1 overflow-y-auto">
            {filteredConvs.length === 0 ? (
              <div className="flex flex-col items-center justify-center h-full text-center px-6">
                <MessageSquare className="w-10 h-10 text-black/10 mb-3" />
                <p className="text-sm text-ink-light">暂无会话</p>
              </div>
            ) : (
              filteredConvs.map(conv => (
                <button
                  key={conv.id}
                  onClick={() => handleSelectConv(conv.id)}
                  className={`w-full flex items-center gap-3 px-4 py-3.5 text-left transition-colors hover:bg-black/3 ${activeId === conv.id ? 'bg-black/5' : ''}`}
                >
                  {conv.avatar
                    ? <img
                      src={conv.avatar}
                      alt={conv.username}
                      onError={() => handleConversationAvatarError(conv.id)}
                      className="w-10 h-10 rounded-full object-cover flex-shrink-0"
                    />
                    : <AvatarPlaceholder name={conv.username} size={40} />
                  }
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center justify-between gap-2 mb-0.5">
                      <span className="font-semibold text-sm text-ink truncate">{conv.username}</span>
                      <span className="text-[10px] text-ink-light flex-shrink-0">{conv.lastTime}</span>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <p className="text-xs text-ink-light truncate">{conv.lastMessage}</p>
                      {conv.unread > 0 && (
                        <span className="flex-shrink-0 w-4 h-4 bg-accent text-white text-[10px] font-bold rounded-full flex items-center justify-center">
                          {conv.unread}
                        </span>
                      )}
                    </div>
                  </div>
                </button>
              ))
            )}
          </div>
        </div>

        <div className="flex-1 flex flex-col min-w-0">
          <AnimatePresence mode="wait">
            {!activeConv ? (
              <motion.div
                key="empty"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                className="flex-1 flex flex-col items-center justify-center text-center px-8"
              >
                <MessageSquare className="w-14 h-14 text-black/8 mb-4" />
                <p className="text-ink-light font-medium">选择一个对话开始聊天</p>
                <p className="text-xs text-ink-light/60 mt-1">你的所有私信都在这里</p>
              </motion.div>
            ) : (
              <motion.div
                key={activeConv.id}
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                className="flex-1 flex flex-col min-h-0"
              >
                <div className="flex items-center gap-3 px-6 py-4 border-b border-black/5 flex-shrink-0">
                  {activeConv.avatar
                    ? <img
                      src={activeConv.avatar}
                      alt={activeConv.username}
                      onError={() => handleConversationAvatarError(activeConv.id)}
                      className="w-9 h-9 rounded-full object-cover"
                    />
                    : <AvatarPlaceholder name={activeConv.username} size={36} />
                  }
                  <span className="font-semibold text-ink">{activeConv.username}</span>
                  <button
                    onClick={() => void handleExportTxt()}
                    disabled={!activeConv.conversationId || exportingTxt}
                    className="ml-auto inline-flex items-center gap-1 rounded-full border border-black/10 px-3 py-1.5 text-xs font-medium text-ink-light transition-colors hover:bg-black/5 hover:text-ink disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    <Download className="h-3.5 w-3.5" />
                    {exportingTxt ? '导出中...' : '导出TXT'}
                  </button>
                </div>

                <div className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
                  {activeConv.hasMore && (
                    <div className="flex justify-center">
                      <button
                        onClick={handleLoadMore}
                        disabled={activeConv.loadingMessages}
                        className="rounded-full border border-black/10 px-3 py-1 text-xs text-ink-light hover:bg-black/5 disabled:opacity-50"
                      >
                        {activeConv.loadingMessages ? '加载中...' : '加载更早消息'}
                      </button>
                    </div>
                  )}

                  {chatError && (
                    <p className="text-center text-xs text-red-600">{chatError}</p>
                  )}

                  {activeConv.messages.map(msg => {
                    const isMe = Number(msg.senderId) === Number(user.id);
                    return (
                      <div key={msg.id} className={`flex items-end gap-2 ${isMe ? 'flex-row-reverse' : 'flex-row'}`}>
                        {!isMe && (
                          activeConv.avatar
                            ? <img
                              src={activeConv.avatar}
                              alt={activeConv.username}
                              onError={() => handleConversationAvatarError(activeConv.id)}
                              className="w-7 h-7 rounded-full object-cover flex-shrink-0 mb-1"
                            />
                            : <AvatarPlaceholder name={activeConv.username} size={28} />
                        )}
                        <div className={`max-w-[60%] ${isMe ? 'items-end' : 'items-start'} flex flex-col gap-1`}>
                          <div className={`px-4 py-2.5 rounded-2xl text-sm leading-relaxed ${isMe
                            ? 'bg-ink text-white rounded-br-sm'
                            : 'bg-black/5 text-ink rounded-bl-sm'
                            }`}>
                            {msg.content}
                          </div>
                          <span className="text-[10px] text-ink-light/50 px-1">{msg.time}</span>
                          {isMe && latestReadMyMessageId != null && Number(msg.id) === Number(latestReadMyMessageId) && (
                            <span className="px-1 text-[10px] font-medium text-emerald-600">已读</span>
                          )}
                        </div>
                      </div>
                    );
                  })}
                  <div ref={messagesEndRef} />
                </div>

                <div className="px-6 py-4 border-t border-black/5 flex-shrink-0">
                  <div className="flex items-center gap-3">
                    <input
                      type="text"
                      value={inputText}
                      onChange={e => setInputText(e.target.value)}
                      onKeyDown={e => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); void handleSend(); } }}
                      placeholder="发送消息..."
                      className="flex-1 rounded-full border border-black/10 bg-black/3 px-4 py-2.5 text-sm text-ink placeholder:text-ink-light/50 focus:border-ink/20 focus:outline-none transition-colors"
                    />
                    <button
                      onClick={() => void handleSend()}
                      disabled={!inputText.trim() || isSending}
                      className="w-10 h-10 rounded-full bg-ink text-white flex items-center justify-center hover:bg-ink/90 transition-colors disabled:opacity-40"
                    >
                      <Send className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              </motion.div>
            )}
          </AnimatePresence>
        </div>
      </div>

      <AnimatePresence>
        {groupModalOpen && (
          <motion.div
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/35 p-4"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={() => {
              setGroupModalOpen(false);
              setGroupTitle('');
              setSelectedInviteeIds([]);
              setMutualUsers([]);
              setGroupError('');
            }}
          >
            <motion.div
              initial={{ opacity: 0, y: 12, scale: 0.98 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: 8, scale: 0.98 }}
              transition={{ duration: 0.2 }}
              onClick={e => e.stopPropagation()}
              className="w-full max-w-xl rounded-2xl border border-black/10 bg-white p-4 shadow-2xl"
            >
              <div className="mb-3 flex items-center justify-between">
                <h2 className="text-sm font-semibold text-ink">新建群聊（仅互关）</h2>
                <button
                  onClick={() => {
                    setGroupModalOpen(false);
                    setGroupTitle('');
                    setSelectedInviteeIds([]);
                    setMutualUsers([]);
                    setGroupError('');
                  }}
                  className="rounded-full bg-black/5 px-3 py-1 text-xs font-medium text-ink-light transition-colors hover:bg-black/10 hover:text-ink"
                >
                  关闭
                </button>
              </div>
              <div className="mb-3">
                <input
                  type="text"
                  value={groupTitle}
                  onChange={e => setGroupTitle(e.target.value)}
                  placeholder="请输入群聊名称"
                  className="w-full rounded-xl border border-black/10 bg-black/[0.02] px-3 py-2 text-sm text-ink outline-none focus:border-ink/30"
                />
              </div>
              <div className="max-h-60 overflow-y-auto rounded-xl border border-black/5 p-2">
                {mutualUsers.length === 0 ? (
                  <p className="px-2 py-2 text-xs text-ink-light">暂无可邀请的互关用户</p>
                ) : (
                  <div className="space-y-1">
                    {mutualUsers.map(item => (
                      <label
                        key={item.userId}
                        className="flex cursor-pointer items-center justify-between rounded-lg px-2 py-2 text-sm transition-colors hover:bg-black/[0.03]"
                      >
                        <div className="flex items-center gap-2">
                          {item.userAvatar ? (
                            <img src={item.userAvatar} alt={item.userName} className="h-6 w-6 rounded-full object-cover" />
                          ) : (
                            <div className="flex h-6 w-6 items-center justify-center rounded-full bg-black/10 text-[10px] text-ink-light">
                              {item.userName?.[0] || '?'}
                            </div>
                          )}
                          <span className="text-ink">{item.userName}</span>
                        </div>
                        <input
                          type="checkbox"
                          checked={selectedInviteeIds.includes(item.userId)}
                          onChange={() => toggleInvitee(item.userId)}
                        />
                      </label>
                    ))}
                  </div>
                )}
              </div>
              {groupError && (
                <p className="mt-2 text-xs text-red-600">{groupError}</p>
              )}
              <div className="mt-3 flex justify-end">
                <button
                  onClick={handleCreateGroup}
                  disabled={groupSubmitting}
                  className="rounded-full bg-ink px-4 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-ink/90 disabled:cursor-not-allowed disabled:opacity-60"
                >
                  {groupSubmitting ? '创建中...' : '确认创建'}
                </button>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

    </div>
  );
}
