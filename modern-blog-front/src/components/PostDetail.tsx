import { useState, useEffect, useCallback, type FormEvent, type Dispatch, type SetStateAction } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import {
  ArrowLeft,
  Share2,
  Bookmark,
  Heart,
  MessageCircle,
  X,
  MoreHorizontal,
  Ban,
  ArrowUp,
  ChevronsLeft,
  ChevronsRight,
  MessageSquare,
} from 'lucide-react';
import { motion, useScroll, useSpring, AnimatePresence } from 'motion/react';
import { useAuth } from '../context/AuthContext';
import { articleApi } from '../api/article';
import { commentApi } from '../api/comment';
import { favoriteApi } from '../api/favorite';
import { userApi } from '../api/user';
import { BlogPost, Comment, FavoriteFolder } from '../types';
import { marked } from 'marked';
import dayjs from 'dayjs';
import relativeTime from 'dayjs/plugin/relativeTime';
import 'dayjs/locale/zh-cn';
dayjs.extend(relativeTime);
dayjs.locale('zh-cn');

const STICKY_TOP_CLASS = 'top-[28vh]';
const HEADING_SCROLL_OFFSET = 96;
const MIN_LOADING_MS = 320;

function formatDate(str?: string) {
  if (!str) return '';
  return new Date(str).toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' });
}

function formatRelativeTime(str?: string) {
  if (!str) return '';
  const diff = dayjs().diff(dayjs(str), 'second');
  if (diff < 60) return '刚刚';
  if (diff < 3600) return `${Math.floor(diff / 60)} 分钟前`;
  if (diff < 86400) return `${Math.floor(diff / 3600)} 小时前`;
  if (diff < 86400 * 30) return `${Math.floor(diff / 86400)} 天前`;
  if (diff < 86400 * 365) return `${Math.floor(diff / 86400 / 30)} 个月前`;
  return dayjs(str).format('YYYY年M月D日');
}

function formatCount(n: number) {
  if (n >= 10000) return `${(n / 10000).toFixed(1).replace(/\.0$/, '')}w`;
  if (n >= 1000) return `${(n / 1000).toFixed(1).replace(/\.0$/, '')}k`;
  return String(n);
}

function stripMarkdownHeading(text: string) {
  return text.replace(/<[^>]+>/g, '').replace(/[#*`_~\[\]]/g, '').trim();
}

function slugifyHeading(text: string) {
  return text
    .toLowerCase()
    .replace(/<[^>]+>/g, '')
    .replace(/[^\u4e00-\u9fa5a-z0-9\s-]/g, '')
    .trim()
    .replace(/\s+/g, '-')
    .replace(/-+/g, '-');
}

function AvatarPlaceholder({ name, size = 48 }: { name?: string; size?: number }) {
  return (
    <div
      className="rounded-full bg-gradient-to-br from-slate-200 to-slate-300 flex items-center justify-center font-medium text-slate-600 flex-shrink-0"
      style={{ width: size, height: size, fontSize: size * 0.35 }}
    >
      {name?.[0]?.toUpperCase() || '?'}
    </div>
  );
}

function PostLoadingSkeleton() {
  return (
    <div className="w-full flex justify-center py-12">
      <div className="w-full max-w-[70rem] px-4 sm:px-6 lg:px-0 flex justify-center gap-8">
        <div className="hidden lg:block w-56">
          <div className={`sticky ${STICKY_TOP_CLASS} space-y-3 animate-pulse`}>
            <div className="h-5 w-20 rounded bg-black/10" />
            <div className="h-3 w-44 rounded bg-black/8" />
            <div className="h-3 w-36 rounded bg-black/8" />
            <div className="h-3 w-40 rounded bg-black/8" />
          </div>
        </div>

        <div className="w-full max-w-[48rem] animate-pulse">
          <div className="h-4 w-24 rounded bg-black/8 mb-8" />
          <div className="h-4 w-32 rounded bg-black/8 mx-auto mb-6" />
          <div className="h-12 w-[85%] rounded bg-black/10 mx-auto mb-4" />
          <div className="h-12 w-[70%] rounded bg-black/10 mx-auto mb-10" />
          <div className="h-12 w-52 rounded-full bg-black/8 mx-auto mb-14" />
          <div className="h-[280px] w-full rounded-3xl bg-black/8 mb-12" />
          <div className="space-y-5">
            <div className="h-4 w-full rounded bg-black/8" />
            <div className="h-4 w-[96%] rounded bg-black/8" />
            <div className="h-4 w-[90%] rounded bg-black/8" />
            <div className="h-4 w-[94%] rounded bg-black/8" />
            <div className="h-4 w-[86%] rounded bg-black/8" />
          </div>
        </div>

        <div className="hidden lg:block w-14">
          <div className={`sticky ${STICKY_TOP_CLASS} space-y-3 animate-pulse`}>
            <div className="h-12 w-12 rounded-full bg-black/10" />
            <div className="h-12 w-12 rounded-full bg-black/10" />
            <div className="h-12 w-12 rounded-full bg-black/10" />
            <div className="h-12 w-12 rounded-full bg-black/10" />
          </div>
        </div>
      </div>
    </div>
  );
}

function LoginToast({ visible, onClose }: { visible: boolean; onClose: () => void }) {
  const navigate = useNavigate();

  useEffect(() => {
    if (!visible) return;
    const timer = window.setTimeout(onClose, 3500);
    return () => window.clearTimeout(timer);
  }, [visible, onClose]);

  return (
    <AnimatePresence>
      {visible && (
        <motion.div
          key="login-toast"
          initial={{ opacity: 0, y: 30, scale: 0.95 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={{ opacity: 0, y: 10, scale: 0.95 }}
          transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
          className="fixed bottom-8 left-1/2 -translate-x-1/2 z-[200]
                     flex items-center gap-4 rounded-2xl bg-ink px-6 py-4 shadow-2xl"
        >
          <p className="text-sm text-white/90 font-medium whitespace-nowrap">登录后即可互动</p>
          <button
            onClick={() => navigate('/login')}
            className="rounded-full bg-white px-4 py-1.5 text-xs font-semibold text-ink hover:bg-white/90 transition-colors flex-shrink-0"
          >
            去登录
          </button>
        </motion.div>
      )}
    </AnimatePresence>
  );
}

function ShareToast({ visible, onClose }: { visible: boolean; onClose: () => void }) {
  useEffect(() => {
    if (!visible) return;
    const timer = window.setTimeout(onClose, 2000);
    return () => window.clearTimeout(timer);
  }, [visible, onClose]);

  return (
    <AnimatePresence>
      {visible && (
        <motion.div
          key="share-toast"
          initial={{ opacity: 0, y: 30, scale: 0.95 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={{ opacity: 0, y: 10, scale: 0.95 }}
          transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
          className="fixed bottom-8 left-1/2 -translate-x-1/2 z-[200]
                     flex items-center gap-4 rounded-2xl bg-ink px-6 py-4 shadow-2xl"
        >
          <p className="text-sm text-white/90 font-medium whitespace-nowrap">分享链接已自动复制到了剪贴板！</p>
        </motion.div>
      )}
    </AnimatePresence>
  );
}

function FavoriteToast({
  visible,
  message,
  actionLabel,
  onAction,
  onClose,
}: {
  visible: boolean;
  message: string;
  actionLabel?: string;
  onAction?: () => void;
  onClose: () => void;
}) {
  useEffect(() => {
    if (!visible) return;
    const timer = window.setTimeout(onClose, actionLabel ? 5000 : 2200);
    return () => window.clearTimeout(timer);
  }, [visible, actionLabel, onClose]);

  return (
    <AnimatePresence>
      {visible && (
        <motion.div
          key="favorite-toast"
          initial={{ opacity: 0, y: 30, scale: 0.95 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={{ opacity: 0, y: 10, scale: 0.95 }}
          transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
          className="fixed bottom-8 left-1/2 z-[210] flex -translate-x-1/2 items-center gap-4 rounded-2xl bg-[#273043] px-6 py-4 shadow-2xl"
        >
          <p className="text-sm font-medium whitespace-nowrap text-white/95">{message}</p>
          {actionLabel && onAction && (
            <button
              onClick={onAction}
              className="text-sm font-medium whitespace-nowrap text-sky-300 transition-colors hover:text-sky-200"
            >
              {actionLabel}
            </button>
          )}
        </motion.div>
      )}
    </AnimatePresence>
  );
}

function FavoriteFolderPickerModal({
  open,
  folders,
  loading,
  onClose,
  onSelect,
  onCreate,
  onUnsave,
  allowUnsave,
}: {
  open: boolean;
  folders: FavoriteFolder[];
  loading: boolean;
  onClose: () => void;
  onSelect: (folder: FavoriteFolder) => void;
  onCreate: () => void;
  onUnsave?: () => void;
  allowUnsave?: boolean;
}) {
  return (
    <AnimatePresence>
      {open && (
        <div className="fixed inset-0 z-[320] flex items-center justify-center p-4">
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="absolute inset-0 bg-black/40 backdrop-blur-sm"
            onClick={onClose}
          />
          <motion.div
            initial={{ opacity: 0, y: 16, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 16, scale: 0.96 }}
            className="relative z-10 w-full max-w-md rounded-[2rem] bg-white p-6 shadow-2xl"
          >
            <div className="mb-4 flex items-center justify-between gap-4">
              <h3 className="font-serif text-2xl font-bold text-ink">选择收藏夹</h3>
              <button onClick={onClose} className="rounded-full p-2 text-ink-light transition-colors hover:bg-black/5 hover:text-ink">
                <X className="h-5 w-5" />
              </button>
            </div>

            {loading ? (
              <div className="flex justify-center py-10">
                <div className="h-6 w-6 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
              </div>
            ) : (
              <div className="space-y-3">
                {folders.map(folder => (
                  <button
                    key={folder.id}
                    onClick={() => onSelect(folder)}
                    className="flex w-full items-center justify-between rounded-2xl border border-black/8 bg-[#f8f8f6] px-4 py-4 text-left transition-colors hover:border-ink/20 hover:bg-black/[0.02]"
                  >
                    <div>
                      <p className="font-medium text-ink">{folder.name}</p>
                      <p className="mt-1 text-xs text-ink-light">{folder.articleCount} 篇文章</p>
                    </div>
                    <span className="text-sm font-medium text-accent">归类</span>
                  </button>
                ))}

                <button
                  onClick={onCreate}
                  className="flex w-full items-center justify-center rounded-2xl border border-dashed border-black/12 px-4 py-4 text-sm font-medium text-ink transition-colors hover:border-ink/25 hover:bg-black/[0.02]"
                >
                  新建收藏夹
                </button>

                {allowUnsave && onUnsave && (
                  <button
                    onClick={onUnsave}
                    className="w-full rounded-2xl bg-black/[0.04] px-4 py-3 text-sm font-medium text-ink-light transition-colors hover:bg-black/[0.07] hover:text-ink"
                  >
                    取消收藏
                  </button>
                )}
              </div>
            )}
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
}

function FavoriteFolderCreateModal({
  open,
  name,
  loading,
  onNameChange,
  onClose,
  onSubmit,
}: {
  open: boolean;
  name: string;
  loading: boolean;
  onNameChange: (value: string) => void;
  onClose: () => void;
  onSubmit: () => void;
}) {
  return (
    <AnimatePresence>
      {open && (
        <div className="fixed inset-0 z-[330] flex items-center justify-center p-4">
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="absolute inset-0 bg-black/40 backdrop-blur-sm"
            onClick={onClose}
          />
          <motion.div
            initial={{ opacity: 0, y: 18, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 18, scale: 0.96 }}
            // 调整为中等弹窗尺寸，避免“新建收藏夹”对话框在常规屏幕上过大。
            className="relative z-10 w-full max-w-lg rounded-3xl bg-white shadow-2xl"
          >
            <div className="flex items-center justify-between border-b border-black/6 px-6 py-4">
              <h3 className="text-xl font-semibold text-ink">新建收藏夹</h3>
              <button onClick={onClose} className="rounded-full p-2 text-ink-light transition-colors hover:bg-black/5 hover:text-ink">
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="px-6 py-5">
              <label className="mb-2 block text-sm font-medium text-ink-light">收藏夹名称</label>
              <input
                value={name}
                onChange={e => onNameChange(e.target.value)}
                placeholder="输入收藏夹名称"
                // 输入框改为常规尺寸，保证视觉紧凑且可读。
                className="w-full rounded-xl border border-black/12 bg-white px-4 py-3 text-base text-ink outline-none focus:border-[#3b82f6] focus:shadow-[0_0_0_3px_rgba(59,130,246,0.15)]"
              />
            </div>

            <div className="flex items-center justify-end gap-3 px-6 pb-6">
              <button
                onClick={onClose}
                className="min-w-[96px] rounded-xl bg-black/[0.06] px-4 py-2 text-sm text-ink-light transition-colors hover:bg-black/[0.1]"
              >
                取消
              </button>
              <button
                onClick={onSubmit}
                disabled={loading}
                className="min-w-[132px] rounded-xl bg-[#3167e3] px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-[#2959cc] disabled:opacity-60"
              >
                {loading ? '处理中...' : '完成并归类'}
              </button>
            </div>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
}

function CommentDrawer({
  open,
  onClose,
  comments,
  setComments,
  commentsLoading,
  commentCount,
  sortType,
  onSortChange,
  user,
  articleId,
  onRequireLogin,
  onCommentCreated,
}: {
  open: boolean;
  onClose: () => void;
  comments: Comment[];
  setComments: Dispatch<SetStateAction<Comment[]>>;
  commentsLoading: boolean;
  commentCount: number;
  sortType: number;
  onSortChange: (v: number) => void;
  user: any;
  articleId: string;
  onRequireLogin: () => void;
  onCommentCreated: () => void;
}) {
  const [commentText, setCommentText] = useState('');
  const [replyTo, setReplyTo] = useState<{ id: number; rootId: number; authorName: string; authorId: number } | null>(null);
  const [expandedReplies, setExpandedReplies] = useState<Record<number, boolean>>({});
  const [replyMap, setReplyMap] = useState<Record<number, Comment[]>>({});
  const [replyLoadingMap, setReplyLoadingMap] = useState<Record<number, boolean>>({});
  const [replyPaginationMap, setReplyPaginationMap] = useState<Record<number, { current: number; pages: number; total: number }>>({});
  const [actionError, setActionError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    const onEsc = (e: KeyboardEvent) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', onEsc);
    return () => window.removeEventListener('keydown', onEsc);
  }, [open, onClose]);

  // 关闭时重置回复状态
  useEffect(() => {
    if (!open) { setReplyTo(null); setCommentText(''); }
  }, [open]);

  useEffect(() => {
    if (!open) {
      setExpandedReplies({});
      setReplyMap({});
      setReplyLoadingMap({});
      setReplyPaginationMap({});
    }
  }, [open]);

  useEffect(() => {
    if (!open) return;
    setActionError(null);
    setExpandedReplies({});
    setReplyMap({});
    setReplyLoadingMap({});
    setReplyPaginationMap({});
  }, [open, sortType, articleId]);

  const fetchReplies = async (rootId: number, current = 1, append = false) => {
    setReplyLoadingMap(prev => ({ ...prev, [rootId]: true }));
    try {
      const res = await commentApi.listReplies(rootId, current, 10);
      const data = res.data ?? {};
      const list = Array.isArray(data.records) ? data.records : [];
      setReplyMap(prev => ({
        ...prev,
        [rootId]: append ? [...(prev[rootId] ?? []), ...list] : list,
      }));
      setReplyPaginationMap(prev => ({
        ...prev,
        [rootId]: {
          current: data.current ?? current,
          pages: data.pages ?? 1,
          total: data.total ?? list.length,
        },
      }));
      setExpandedReplies(prev => ({ ...prev, [rootId]: true }));
    } catch {
      setReplyMap(prev => ({ ...prev, [rootId]: append ? (prev[rootId] ?? []) : [] }));
    } finally {
      setReplyLoadingMap(prev => ({ ...prev, [rootId]: false }));
    }
  };

  const toggleReplies = async (comment: Comment) => {
    const rootId = comment.id;
    if (expandedReplies[rootId]) {
      setExpandedReplies(prev => ({ ...prev, [rootId]: false }));
      return;
    }
    if (replyMap[rootId]) {
      setExpandedReplies(prev => ({ ...prev, [rootId]: true }));
      return;
    }
    await fetchReplies(rootId);
  };

  const loadMoreReplies = async (rootId: number) => {
    const pageInfo = replyPaginationMap[rootId];
    if (!pageInfo || pageInfo.current >= pageInfo.pages) return;
    await fetchReplies(rootId, pageInfo.current + 1, true);
  };

  const handleLike = async (comment: Comment) => {
    if (!user) { onRequireLogin(); return; }
    const newAction = comment.isLiked ? 0 : 1;
    try {
      setActionError(null);
      await commentApi.toggleLike(comment.id, newAction);
      setComments(prev => prev.map(c =>
        c.id === comment.id
          ? { ...c, isLiked: !c.isLiked, likeCount: (c.likeCount ?? 0) + (newAction === 1 ? 1 : -1) }
          : c
      ));
      setReplyMap(prev => Object.fromEntries(
        Object.entries(prev).map(([rootId, replies]) => [
          rootId,
          replies.map(reply =>
            reply.id === comment.id
              ? { ...reply, isLiked: !reply.isLiked, likeCount: (reply.likeCount ?? 0) + (newAction === 1 ? 1 : -1) }
              : reply
          ),
        ])
      ));
    } catch {
      setActionError('评论点赞失败，请稍后重试');
    }
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!commentText.trim() || !user) return;
    try {
      setActionError(null);
      const res = await commentApi.publish({
        articleId,
        content: commentText,
        rootCommentId: replyTo?.rootId ?? null,
        replyCommentId: replyTo?.id ?? null,
        targetUserId: replyTo?.authorId ?? null,
      });
      const created: Comment = res.data
        ? {
            ...res.data,
            isLiked: res.data.isLiked ?? false,
            replyToUserName: replyTo?.authorName,
          }
        : {
            id: Date.now(),
            content: commentText,
            createTime: new Date().toISOString(),
            authorId: Number(user.id),
            authorName: user.username,
            authorAvatar: user.avatar || undefined,
            rootId: replyTo?.rootId ?? 0,
            parentId: replyTo?.id ?? 0,
            replyToUserId: replyTo?.authorId ?? 0,
            replyToUserName: replyTo?.authorName,
            isLiked: false,
            likeCount: 0,
          };
      if (replyTo) {
        setComments(prev => prev.map(comment =>
          comment.id === replyTo.rootId
            ? { ...comment, responseCount: (comment.responseCount ?? 0) + 1 }
            : comment
        ));
        setReplyMap(prev => {
          const existing = prev[replyTo.rootId];
          if (!existing) return prev;
          return {
            ...prev,
            [replyTo.rootId]: [...existing, created],
          };
        });
      } else {
        setComments(prev => [created, ...prev]);
      }
      onCommentCreated();
      setCommentText('');
      setReplyTo(null);
    } catch {
      setActionError('发表评论失败，请稍后重试');
    }
  };

  return (
    <AnimatePresence>
      {open && (
        <>
          <motion.div
            key="drawer-overlay"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.2 }}
            onClick={onClose}
            className="fixed inset-0 z-[300]"
          />
          <motion.aside
            key="drawer-panel"
            initial={{ x: '100%' }}
            animate={{ x: 0 }}
            exit={{ x: '100%' }}
            transition={{ type: 'spring', damping: 30, stiffness: 300, mass: 0.8 }}
            className="fixed top-0 right-0 bottom-0 z-[301] w-full max-w-md bg-paper shadow-2xl
                       flex flex-col border-l border-black/5"
          >
            {/* 头部 */}
            <div className="flex items-center justify-between px-6 py-5 border-b border-black/5 flex-shrink-0">
              <h3 className="font-serif text-xl font-bold text-ink flex items-center gap-2">
                <MessageCircle className="h-5 w-5 text-accent" />
                评论 ({commentCount})
              </h3>
              <button
                onClick={onClose}
                className="p-2 rounded-full hover:bg-black/5 text-ink-light hover:text-ink transition-colors"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            {/* 排序选项 */}
            <div className="flex px-6 border-b border-black/5 flex-shrink-0">
              {([{ label: '热门', value: 0 }, { label: '最新', value: 1 }] as const).map(tab => (
                <button
                  key={tab.value}
                  onClick={() => onSortChange(tab.value)}
                  className={`py-2.5 mr-6 text-sm font-medium border-b-2 -mb-px transition-colors
                    ${sortType === tab.value ? 'border-ink text-ink' : 'border-transparent text-ink-light hover:text-ink'}`}
                >
                  {tab.label}
                </button>
              ))}
            </div>

            {/* 评论列表 */}
            <div className="flex-1 overflow-y-auto px-6 py-5 space-y-6">
              {commentsLoading ? (
                <div className="flex justify-center py-12">
                  <div className="h-6 w-6 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
                </div>
              ) : comments.length === 0 ? (
                <p className="text-center text-ink-light/60 text-sm py-8">还没有评论，来说第一句吧</p>
              ) : comments.map(comment => (
                <div key={comment.id} className="flex gap-3">
                  {comment.userAvatar || comment.authorAvatar
                    ? <img src={comment.userAvatar || comment.authorAvatar} alt={comment.username || comment.authorName} className="w-9 h-9 rounded-full object-cover flex-shrink-0" />
                    : <AvatarPlaceholder name={comment.username || comment.authorName} size={36} />
                  }
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-2 mb-1">
                      <span className="font-medium text-ink text-sm truncate">{comment.username || comment.authorName || '匿名'}</span>
                      <span className="text-[10px] text-ink-light flex-shrink-0">{formatRelativeTime(comment.createTime)}</span>
                    </div>
                    <p className="text-ink/80 text-sm leading-relaxed">{comment.content}</p>
                    <div className="flex items-center gap-4 mt-2">
                      <button
                        onClick={() => handleLike(comment)}
                        className={`flex items-center gap-1 text-xs transition-colors
                          ${comment.isLiked ? 'text-red-500' : 'text-ink-light hover:text-red-400'}`}
                      >
                        <Heart className={`w-3.5 h-3.5 ${comment.isLiked ? 'fill-current' : ''}`} />
                        {(comment.likeCount ?? 0) > 0 && <span>{comment.likeCount}</span>}
                      </button>
                      <button
                        onClick={() => setReplyTo(
                          replyTo?.id === comment.id
                            ? null
                            : {
                              id: comment.id,
                              rootId: comment.rootId && comment.rootId !== 0 ? comment.rootId : comment.id,
                              authorName: comment.username || comment.authorName || '匿名',
                              authorId: comment.authorId ?? comment.userId ?? 0,
                            }
                        )}
                        className={`text-xs transition-colors
                          ${replyTo?.id === comment.id ? 'text-accent font-medium' : 'text-ink-light hover:text-ink'}`}
                      >
                        回复
                      </button>
                      {(comment.responseCount ?? 0) > 0 && (
                        <button
                          onClick={() => toggleReplies(comment)}
                          className="text-xs text-accent transition-colors hover:text-accent/80"
                        >
                          {expandedReplies[comment.id]
                            ? `收起回复`
                            : `展开 ${comment.responseCount} 条回复`}
                        </button>
                      )}
                    </div>

                    {expandedReplies[comment.id] && (
                      <div className="mt-3 space-y-3 rounded-2xl bg-black/[0.03] px-3 py-3">
                        {replyLoadingMap[comment.id] && !(replyMap[comment.id]?.length > 0) ? (
                          <div className="flex justify-center py-3">
                            <div className="h-5 w-5 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
                          </div>
                        ) : (
                          <>
                            {(replyMap[comment.id] ?? []).map(reply => (
                              <div key={reply.id} className="flex gap-3">
                                {reply.avatar || reply.userAvatar || reply.authorAvatar
                                  ? <img src={reply.avatar || reply.userAvatar || reply.authorAvatar} alt={reply.userName || reply.username || reply.authorName} className="h-8 w-8 rounded-full object-cover flex-shrink-0" />
                                  : <AvatarPlaceholder name={reply.userName || reply.username || reply.authorName} size={32} />
                                }
                                <div className="min-w-0 flex-1">
                                  <div className="mb-1 flex items-center gap-2 text-xs">
                                    <span className="font-medium text-ink truncate">{reply.userName || reply.username || reply.authorName || '匿名'}</span>
                                    <span className="text-ink-light">{formatRelativeTime(reply.createTime)}</span>
                                  </div>
                                  <p className="text-sm leading-relaxed text-ink/80">
                                    {reply.replyToUserName && (
                                      <span className="mr-1 text-ink-light">回复 @{reply.replyToUserName}</span>
                                    )}
                                    {reply.content}
                                  </p>
                                  <div className="mt-2 flex items-center gap-4">
                                    <button
                                      onClick={() => handleLike(reply)}
                                      className={`flex items-center gap-1 text-xs transition-colors ${
                                        reply.isLiked ? 'text-red-500' : 'text-ink-light hover:text-red-400'
                                      }`}
                                    >
                                      <Heart className={`h-3.5 w-3.5 ${reply.isLiked ? 'fill-current' : ''}`} />
                                      {(reply.likeCount ?? 0) > 0 && <span>{reply.likeCount}</span>}
                                    </button>
                                    <button
                                      onClick={() => setReplyTo(
                                        replyTo?.id === reply.id
                                          ? null
                                          : {
                                              id: reply.id,
                                              rootId: comment.id,
                                              authorName: reply.userName || reply.username || reply.authorName || '匿名',
                                              authorId: reply.userId ?? reply.authorId ?? 0,
                                            }
                                      )}
                                      className={`text-xs transition-colors ${
                                        replyTo?.id === reply.id ? 'text-accent font-medium' : 'text-ink-light hover:text-ink'
                                      }`}
                                    >
                                      回复
                                    </button>
                                  </div>
                                </div>
                              </div>
                            ))}

                            {replyLoadingMap[comment.id] && (replyMap[comment.id]?.length ?? 0) > 0 && (
                              <div className="text-center text-xs text-ink-light">加载中...</div>
                            )}

                            {(replyPaginationMap[comment.id]?.current ?? 1) < (replyPaginationMap[comment.id]?.pages ?? 1) && (
                              <button
                                onClick={() => loadMoreReplies(comment.id)}
                                className="text-xs font-medium text-accent transition-colors hover:text-accent/80"
                              >
                                查看更多回复
                              </button>
                            )}
                          </>
                        )}
                      </div>
                    )}
                  </div>
                </div>
              ))}
            </div>

            {/* 输入框 */}
            <form onSubmit={handleSubmit} className="px-6 py-4 border-t border-black/5 flex-shrink-0">
              {actionError && (
                <div className="mb-2 text-xs text-red-500">{actionError}</div>
              )}
              {replyTo && (
                <div className="flex items-center justify-between mb-2 text-xs text-ink-light">
                  <span>回复 <span className="font-medium text-ink">@{replyTo.authorName}</span></span>
                  <button type="button" onClick={() => setReplyTo(null)} className="hover:text-ink transition-colors">
                    <X className="w-3 h-3" />
                  </button>
                </div>
              )}
              <div className="flex gap-3">
                <input
                  type="text"
                  value={commentText}
                  onChange={(e) => setCommentText(e.target.value)}
                  placeholder={replyTo ? `回复 @${replyTo.authorName}…` : user ? '写下你的评论…' : '请先登录'}
                  disabled={!user}
                  className="flex-1 rounded-full border border-black/10 bg-white px-4 py-2.5 text-sm text-ink
                             placeholder:text-ink-light/50 focus:border-ink/30 focus:outline-none transition-colors"
                />
                <button
                  type="submit"
                  disabled={!user || !commentText.trim()}
                  className="rounded-full bg-ink px-5 py-2.5 text-sm font-medium text-white
                             hover:bg-ink/90 transition-colors disabled:opacity-40 disabled:cursor-not-allowed flex-shrink-0"
                >
                  发送
                </button>
              </div>
            </form>
          </motion.aside>
        </>
      )}
    </AnimatePresence>
  );
}

function usePostToc(content: string | undefined) {
  const [toc, setToc] = useState<{ id: string; text: string; level: number }[]>([]);
  const [htmlContent, setHtmlContent] = useState('');
  const [activeId, setActiveId] = useState<string>('');

  useEffect(() => {
    if (!content) {
      setToc([]);
      setHtmlContent('');
      setActiveId('');
      return;
    }

    const renderer = new marked.Renderer();
    const headings: { id: string; text: string; level: number }[] = [];
    const slugCount = new Map<string, number>();

    renderer.heading = function ({ tokens, depth, raw = '' }) {
      const headingText = stripMarkdownHeading(raw);
      const baseSlug = slugifyHeading(headingText) || `section-${headings.length + 1}`;
      const count = slugCount.get(baseSlug) || 0;
      const id = count === 0 ? baseSlug : `${baseSlug}-${count + 1}`;
      slugCount.set(baseSlug, count + 1);

      headings.push({ id, text: headingText, level: depth });
      return `<h${depth} id="${id}">${this.parser.parseInline(tokens)}</h${depth}>`;
    };

    const html = marked.parse(content, {
      renderer,
      gfm: true,
      breaks: true,
    }) as string;

    setToc(headings);
    setHtmlContent(html);
  }, [content]);

  useEffect(() => {
    if (toc.length === 0) {
      setActiveId('');
      return;
    }

    const headingElements = toc
      .map(item => document.getElementById(item.id))
      .filter((el): el is HTMLElement => Boolean(el));

    if (headingElements.length === 0) {
      setActiveId('');
      return;
    }

    const computeActiveHeading = () => {
      let nextActiveId = headingElements[0].id;

      for (const heading of headingElements) {
        const top = heading.getBoundingClientRect().top;
        if (top - HEADING_SCROLL_OFFSET <= 0) {
          nextActiveId = heading.id;
          continue;
        }
        break;
      }

      setActiveId(prev => (prev === nextActiveId ? prev : nextActiveId));
    };

    let ticking = false;
    const onScroll = () => {
      if (ticking) return;
      ticking = true;
      window.requestAnimationFrame(() => {
        computeActiveHeading();
        ticking = false;
      });
    };

    window.requestAnimationFrame(computeActiveHeading);
    window.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('resize', computeActiveHeading);

    return () => {
      window.removeEventListener('scroll', onScroll);
      window.removeEventListener('resize', computeActiveHeading);
    };
  }, [toc]);

  return { toc, htmlContent, activeId };
}

function TocSidebar({
  toc,
  activeId,
}: {
  toc: { id: string; text: string; level: number }[];
  activeId: string;
}) {
  if (toc.length === 0) return null;

  return (
    <AnimatePresence>
      <motion.div
        initial={{ opacity: 0, x: -20 }}
        animate={{ opacity: 1, x: 0 }}
        exit={{ opacity: 0, x: -20, transition: { duration: 0.2 } }}
        className={`hidden lg:block sticky ${STICKY_TOP_CLASS} self-start w-56 max-h-[56vh] overflow-y-auto pr-4 mr-20 flex-shrink-0 z-40 -ml-32`}
      >
        <div className="mb-4 pl-3 border-l-4 border-transparent">
          <h4 className="font-serif text-lg font-bold text-ink">目录</h4>
        </div>

        <nav className="flex flex-col space-y-1.5 text-sm">
          {toc.map(item => (
            <button
              key={item.id}
              onClick={() => {
                const el = document.getElementById(item.id);
                if (!el) return;
                const y = el.getBoundingClientRect().top + window.scrollY - HEADING_SCROLL_OFFSET;
                window.scrollTo({ top: y, behavior: 'smooth' });
              }}
              aria-current={item.id === activeId ? 'true' : undefined}
              className={`text-left truncate py-1 border-l-2 transition-colors duration-200
                ${item.level === 1 ? 'pl-3' : item.level === 2 ? 'pl-5' : 'pl-7'}
                ${item.id === activeId
                  ? 'border-accent text-accent font-medium'
                  : 'border-transparent text-ink-light hover:text-ink hover:border-black/10'}`}
            >
              {stripMarkdownHeading(item.text)}
            </button>
          ))}
        </nav>
      </motion.div>
    </AnimatePresence>
  );
}

export function PostDetail() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { user } = useAuth();

  const [post, setPost] = useState<BlogPost | null>(null);
  const [comments, setComments] = useState<Comment[]>([]);
  const [loading, setLoading] = useState(true);
  const [sortType, setSortType] = useState(0);
  const [isLiked, setIsLiked] = useState(false);
  const [isSaved, setIsSaved] = useState(false);
  const [likeCount, setLikeCount] = useState(0);
  const [saveCount, setSaveCount] = useState(0);
  const [isFollowing, setIsFollowing] = useState(false);
  const [showToast, setShowToast] = useState(false);
  const [showShareToast, setShowShareToast] = useState(false);
  const [favoriteToast, setFavoriteToast] = useState<{ message: string; actionLabel?: string } | null>(null);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [moreMenuOpen, setMoreMenuOpen] = useState(false);
  const [isBlocked, setIsBlocked] = useState(false);
  const [showBackToTop, setShowBackToTop] = useState(false);
  const [favoriteFolders, setFavoriteFolders] = useState<FavoriteFolder[]>([]);
  const [favoriteFoldersLoaded, setFavoriteFoldersLoaded] = useState(false);
  const [favoriteFoldersLoading, setFavoriteFoldersLoading] = useState(false);
  const [showFavoritePicker, setShowFavoritePicker] = useState(false);
  const [showFavoriteCreateModal, setShowFavoriteCreateModal] = useState(false);
  const [favoriteFolderName, setFavoriteFolderName] = useState('');
  const [favoriteFolderCreateLoading, setFavoriteFolderCreateLoading] = useState(false);

  const { toc, htmlContent, activeId } = usePostToc(post?.content);

  useEffect(() => {
    const onScroll = () => setShowBackToTop(window.scrollY > 300);
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const { scrollYProgress } = useScroll();
  const scaleX = useSpring(scrollYProgress, { stiffness: 100, damping: 30, restDelta: 0.001 });

  useEffect(() => {
    if (!id) return;

    let cancelled = false;
    const startedAt = Date.now();

    window.scrollTo(0, 0);
    setLoading(true);
    setPost(null);
    setComments([]);
    setDrawerOpen(false);
    setMoreMenuOpen(false);

    const settleLoading = () => {
      const elapsed = Date.now() - startedAt;
      const delay = Math.max(0, MIN_LOADING_MS - elapsed);
      window.setTimeout(() => {
        if (!cancelled) setLoading(false);
      }, delay);
    };

    const detailPromise = articleApi.detail(id)
      .then((artRes) => {
        if (cancelled) return;

        const d = artRes.data;
        const mapped: BlogPost = {
          id: d.id,
          title: d.title,
          content: d.content,
          summary: d.summary,
          status: d.status ?? 1,
          isTop: d.isTop ?? 0,
          createTime: d.createTime,
          updateTime: d.updateTime ?? d.createTime,
          authorId: d.authorId,
          authorName: d.authorName,
          authorAvatar: d.authorAvatar || undefined,
          categoryId: d.categoryId,
          categoryName: d.categoryName,
          coverImage: d.coverUrl || d.coverImage || undefined,
          tags: d.tags,
          readTime: d.readTime,
          stat: {
            viewCount: d.viewCount ?? d.stat?.viewCount ?? 0,
            likeCount: d.likeCount ?? d.stat?.likeCount ?? 0,
            favoriteCount: d.collectCount ?? d.favoriteCount ?? d.stat?.favoriteCount ?? 0,
            commentCount: d.commentCount ?? d.stat?.commentCount ?? 0,
            hotScore: d.hotScore ?? d.stat?.hotScore ?? 0,
          },
        };

        setPost(mapped);
        setIsLiked(Boolean(d.isLiked));
        setIsSaved(Boolean(d.isCollected));
        setLikeCount(mapped.stat.likeCount);
        setSaveCount(mapped.stat.favoriteCount);

        const relationPromise = user && mapped.authorId
          ? userApi.relation(mapped.authorId).then(res => {
            setIsFollowing(res.data.isFollowing);
            setIsBlocked(res.data.isBlocked);
          }).catch(() => { })
          : Promise.resolve();

        return Promise.allSettled([relationPromise]);
      })
      .catch(() => {
        if (!cancelled) setPost(null);
      });

    Promise.allSettled([detailPromise]).finally(settleLoading);

    return () => {
      cancelled = true;
    };
  }, [id]);

  const [commentsLoading, setCommentsLoading] = useState(false);

  // 懒加载评论：抽屉打开或排序切换时重新请求
  useEffect(() => {
    if (!drawerOpen || !id) return;
    setCommentsLoading(true);
    setComments([]);
    commentApi.list(id, 20, sortType)
      .then((cmtRes) => {
        const list = cmtRes.data?.list ?? cmtRes.data?.records ?? cmtRes.data ?? [];
        setComments(Array.isArray(list) ? list : []);
      })
      .catch(() => setComments([]))
      .finally(() => setCommentsLoading(false));
  }, [drawerOpen, id, sortType]);

  const requireLogin = useCallback((action: () => void) => {
    if (!user) {
      setShowToast(true);
      return;
    }
    action();
  }, [user]);

  const loadFavoriteFolders = useCallback(async (force = false) => {
    if (favoriteFoldersLoaded && !force) {
      return favoriteFolders;
    }
    setFavoriteFoldersLoading(true);
    try {
      const res = await favoriteApi.myFolders();
      const folders = res.data || [];
      setFavoriteFolders(folders);
      setFavoriteFoldersLoaded(true);
      return folders;
    } finally {
      setFavoriteFoldersLoading(false);
    }
  }, [favoriteFolders, favoriteFoldersLoaded]);

  const showFavoriteMessage = useCallback((message: string, actionLabel?: string) => {
    setFavoriteToast({ message, actionLabel });
  }, []);

  const openFavoriteCreateModal = useCallback(() => {
    setShowFavoritePicker(false);
    setFavoriteFolderName('');
    setShowFavoriteCreateModal(true);
    setFavoriteToast(null);
  }, []);

  const handleLike = () => requireLogin(async () => {
    try {
      const newAction = isLiked ? 0 : 1;
      await articleApi.toggleLike(id!, newAction);
      setIsLiked(!isLiked);
      setLikeCount(c => isLiked ? c - 1 : c + 1);
    } catch {
      // no-op
    }
  });

  const handleAssignToFolder = async (folder: FavoriteFolder) => {
    if (!id) return;
    try {
      if (isSaved) {
        await favoriteApi.assignArticle(id, folder.id);
      } else {
        await articleApi.collect(id, 1, folder.id);
        setIsSaved(true);
        setSaveCount(c => c + 1);
      }
      setShowFavoritePicker(false);
      showFavoriteMessage(`已成功归类至「${folder.name}」`);
      setFavoriteFolders(prev => prev.map(item =>
        item.id === folder.id ? { ...item, articleCount: item.articleCount + (isSaved ? 0 : 1) } : item
      ));
    } catch {
      // no-op
    }
  };

  const handleUnsave = async () => {
    if (!id || !isSaved) return;
    try {
      await articleApi.collect(id, 0);
      setIsSaved(false);
      setSaveCount(c => Math.max(0, c - 1));
      setShowFavoritePicker(false);
      setFavoriteToast(null);
    } catch {
      // no-op
    }
  };

  const handleCreateFavoriteFolder = async () => {
    if (!id || !favoriteFolderName.trim()) return;
    setFavoriteFolderCreateLoading(true);
    try {
      const res = await favoriteApi.createFolder({ name: favoriteFolderName.trim(), isPublic: 0 });
      const created = res.data;
      setFavoriteFolders(prev => [created, ...prev]);
      setFavoriteFoldersLoaded(true);
      if (isSaved) {
        await favoriteApi.assignArticle(id, created.id);
      } else {
        await articleApi.collect(id, 1, created.id);
        setIsSaved(true);
        setSaveCount(c => c + 1);
      }
      setShowFavoriteCreateModal(false);
      setFavoriteFolderName('');
      showFavoriteMessage(`已成功归类至「${created.name}」`);
    } catch {
      // no-op
    } finally {
      setFavoriteFolderCreateLoading(false);
    }
  };

  const handleSave = () => requireLogin(async () => {
    if (!id) return;
    try {
      if (isSaved) {
        await articleApi.collect(id, 0);
        setIsSaved(false);
        setSaveCount(c => Math.max(0, c - 1));
        setShowFavoritePicker(false);
        setFavoriteToast(null);
        return;
      }

      const folders = await loadFavoriteFolders();
      if (folders.length === 0) {
        await articleApi.collect(id, 1, null);
        setIsSaved(true);
        setSaveCount(c => c + 1);
        showFavoriteMessage('已收藏', '创建收藏夹归类 >');
        return;
      }
      setShowFavoritePicker(true);
    } catch {
      // no-op
    }
  });

  const handleFollow = () => requireLogin(async () => {
    if (!post?.authorId || Number(post.authorId) === Number(user?.id)) return;
    try {
      if (isFollowing) {
        await userApi.unfollow(post.authorId);
        setIsFollowing(false);
      } else {
        await userApi.follow(post.authorId);
        setIsFollowing(true);
      }
    } catch {
      // ignore
    }
  });

  const handleBlock = () => requireLogin(async () => {
    if (!post?.authorId || Number(post.authorId) === Number(user?.id)) return;
    try {
      if (isBlocked) {
        await userApi.unblock(post.authorId);
      } else {
        await userApi.block(post.authorId);
      }
      setIsBlocked(!isBlocked);
    } catch {
      // ignore
    }
    setMoreMenuOpen(false);
  });

  const handleMessage = () => requireLogin(() => {
    if (!post?.authorId || Number(post.authorId) === Number(user?.id)) return;
    navigate(`/messages?user=${post.authorId}`);
  });

  const handleShare = async () => {
    if (!id) return;
    try {
      const res = await articleApi.share(id);
      const url = res.data;
      if (url) {
        if (navigator.clipboard && window.isSecureContext) {
          await navigator.clipboard.writeText(url);
        } else {
          // fallback for non-secure contexts (e.g. local IP)
          const textArea = document.createElement("textarea");
          textArea.value = url;
          document.body.appendChild(textArea);
          textArea.select();
          document.execCommand('copy');
          document.body.removeChild(textArea);
        }
        setShowShareToast(true);
      }
    } catch (err) {
      console.error("分享失败:", err);
    }
  };

  const handleCommentCreated = useCallback(() => {
    setPost(prev => {
      if (!prev) return prev;
      const nextStat = {
        viewCount: prev.stat?.viewCount ?? 0,
        likeCount: prev.stat?.likeCount ?? 0,
        favoriteCount: prev.stat?.favoriteCount ?? 0,
        commentCount: (prev.stat?.commentCount ?? 0) + 1,
        hotScore: prev.stat?.hotScore ?? 0,
      };
      return { ...prev, stat: nextStat };
    });
  }, []);

  const commentCount = post?.stat?.commentCount ?? comments.length;

  if (loading) {
    return <PostLoadingSkeleton />;
  }

  if (!post) {
    return (
      <div className="min-h-[50vh] flex flex-col items-center justify-center">
        <h2 className="text-2xl font-serif font-bold text-ink mb-4">未找到文章</h2>
        <Link to="/" className="text-accent hover:underline flex items-center gap-2">
          <ArrowLeft className="h-4 w-4" /> 返回首页
        </Link>
      </div>
    );
  }

  return (
    <>
      <div className="fixed top-0 left-0 right-0 h-1 bg-black/5 z-[120]">
        <motion.div className="h-full bg-accent" style={{ scaleX, transformOrigin: '0% 50%' }} />
      </div>

      <LoginToast visible={showToast} onClose={() => setShowToast(false)} />
      <ShareToast visible={showShareToast} onClose={() => setShowShareToast(false)} />
      <FavoriteToast
        visible={Boolean(favoriteToast)}
        message={favoriteToast?.message || ''}
        actionLabel={favoriteToast?.actionLabel}
        onAction={openFavoriteCreateModal}
        onClose={() => setFavoriteToast(null)}
      />
      <FavoriteFolderPickerModal
        open={showFavoritePicker}
        folders={favoriteFolders}
        loading={favoriteFoldersLoading}
        onClose={() => setShowFavoritePicker(false)}
        onSelect={handleAssignToFolder}
        onCreate={openFavoriteCreateModal}
        onUnsave={handleUnsave}
        allowUnsave={isSaved}
      />
      <FavoriteFolderCreateModal
        open={showFavoriteCreateModal}
        name={favoriteFolderName}
        loading={favoriteFolderCreateLoading}
        onNameChange={setFavoriteFolderName}
        onClose={() => setShowFavoriteCreateModal(false)}
        onSubmit={handleCreateFavoriteFolder}
      />

      <CommentDrawer
        open={drawerOpen}
        onClose={() => setDrawerOpen(false)}
        comments={comments}
        setComments={setComments}
        commentsLoading={commentsLoading}
        commentCount={commentCount}
        sortType={sortType}
        onSortChange={setSortType}
        user={user}
        articleId={id!}
        onRequireLogin={() => setShowToast(true)}
        onCommentCreated={handleCommentCreated}
      />

      <div className="relative w-full flex justify-center">
        <motion.div
          layout
          className="relative flex justify-center max-w-[70rem] w-full"
          style={{ marginRight: drawerOpen ? '20rem' : '0' }}
          transition={{ type: 'spring', damping: 30, stiffness: 300 }}
        >
          <TocSidebar
            toc={toc}
            activeId={activeId}
          />

          <div className={`hidden lg:flex sticky ${STICKY_TOP_CLASS} flex-col gap-4 self-start ml-12 z-40 order-last`}>
            <button onClick={handleLike} className="group flex flex-col items-center gap-1" aria-label="Like">
              <div className={`p-3.5 rounded-full shadow-md transition-all duration-200 group-hover:shadow-lg group-hover:scale-105
                ${isLiked ? 'bg-red-50 text-red-500' : 'bg-white text-ink-light group-hover:text-red-400'}`}
              >
                <Heart className={`h-[22px] w-[22px] ${isLiked ? 'fill-current' : ''}`} />
              </div>
              <span className={`text-[11px] font-semibold ${isLiked ? 'text-red-500' : 'text-ink-light/60'}`}>
                {formatCount(likeCount)}
              </span>
            </button>

            <button onClick={handleSave} className="group flex flex-col items-center gap-1" aria-label="Save">
              <div className={`p-3.5 rounded-full shadow-md transition-all duration-200 group-hover:shadow-lg group-hover:scale-105
                ${isSaved ? 'bg-amber-50 text-amber-500' : 'bg-white text-ink-light group-hover:text-amber-400'}`}
              >
                <Bookmark className={`h-[22px] w-[22px] ${isSaved ? 'fill-current' : ''}`} />
              </div>
              <span className={`text-[11px] font-semibold ${isSaved ? 'text-amber-500' : 'text-ink-light/60'}`}>
                {formatCount(saveCount)}
              </span>
            </button>

            <button onClick={() => setDrawerOpen(true)} className="group flex flex-col items-center gap-1" aria-label="Comments">
              <div className={`p-3.5 rounded-full shadow-md transition-all duration-200 group-hover:shadow-lg group-hover:scale-105
                ${drawerOpen ? 'bg-accent/10 text-accent' : 'bg-white text-ink-light group-hover:text-accent'}`}
              >
                <MessageCircle className="h-[22px] w-[22px]" />
              </div>
              <span className={`text-[11px] font-semibold ${drawerOpen ? 'text-accent' : 'text-ink-light/60'}`}>
                {formatCount(commentCount)}
              </span>
            </button>

            <button onClick={handleShare} className="group flex flex-col items-center gap-1" aria-label="Share">
              <div className="p-3.5 rounded-full bg-white shadow-md text-ink-light group-hover:text-ink group-hover:shadow-lg group-hover:scale-105 transition-all duration-200">
                <Share2 className="h-[22px] w-[22px]" />
              </div>
            </button>

            <AnimatePresence>
              {showBackToTop && (
                <motion.button
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: 10 }}
                  onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
                  className="group flex flex-col items-center gap-1 mt-4"
                  aria-label="Back to Top"
                  title="回到顶部"
                >
                  <div className="p-3.5 rounded-full bg-white shadow-md text-ink-light group-hover:text-ink group-hover:shadow-lg transition-all duration-200">
                    <ArrowUp className="h-[22px] w-[22px]" />
                  </div>
                </motion.button>
              )}
            </AnimatePresence>
          </div>

          <motion.article
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.6, ease: [0.22, 1, 0.36, 1] }}
            className="w-full max-w-[48rem] px-4 sm:px-6 py-12 flex-shrink-0"
          >
            <button
              onClick={() => navigate(-1)}
              className="inline-flex items-center gap-2 text-sm font-medium text-ink-light hover:text-ink transition-colors mb-8"
            >
              <ArrowLeft className="h-4 w-4" /> 返回
            </button>

            <header className="mb-12 text-center">
              <div className="flex items-center justify-center gap-2 text-xs font-medium uppercase tracking-wider text-accent mb-6">
                <span>{post.categoryName || '未分类'}</span>
                {post.readTime && (
                  <>
                    <span className="text-ink-light/40">·</span>
                    <span className="text-ink-light normal-case tracking-normal font-normal">{post.readTime} 分钟阅读</span>
                  </>
                )}
              </div>

              <h1 className="font-serif text-4xl md:text-5xl lg:text-6xl font-bold text-ink leading-tight mb-10 max-w-3xl mx-auto">
                {post.title}
              </h1>

              <div className="flex items-center justify-center gap-4">
                <div className="relative group flex-shrink-0">
                  <Link to={`/profile/${post.authorId}`} aria-label="进入主页">
                    {post.authorAvatar
                      ? <img src={post.authorAvatar} alt={post.authorName} className="h-12 w-12 rounded-full object-cover shadow-sm transition-transform hover:scale-105" />
                      : <AvatarPlaceholder name={post.authorName} size={48} />
                    }
                  </Link>
                  {Number(post.authorId) !== Number(user?.id) && (
                    <button
                      onClick={handleFollow}
                      className={`absolute -bottom-1 -right-1 flex h-5 w-5 items-center justify-center rounded-full
                      border-2 border-paper text-[10px] font-bold text-white transition-all duration-200 
                      ${isFollowing ? 'bg-emerald-500 hover:bg-red-500 cursor-pointer' : 'bg-red-500 hover:scale-110 cursor-pointer'}`}
                      title={isFollowing ? '取消关注' : '关注'}
                      aria-label={isFollowing ? '取消关注' : '关注'}
                    >
                      {isFollowing ? '✓' : '+'}
                    </button>
                  )}
                </div>

                <div className="text-left">
                  {Number(post.authorId) !== Number(user?.id) && (
                    <Link to={`/profile/${post.authorId}`} className="text-sm font-semibold text-ink hover:text-accent transition-colors">
                      {post.authorName || '匿名'}
                    </Link>
                  )}
                  <p className="text-xs text-ink-light">{formatDate(post.createTime)}</p>
                </div>

                {Number(post.authorId) !== Number(user?.id) && (
                  <div className="relative ml-2">
                    <button
                      onClick={() => setMoreMenuOpen(!moreMenuOpen)}
                      className="p-2 rounded-full hover:bg-black/5 text-ink-light hover:text-ink transition-colors"
                    >
                      <MoreHorizontal className="h-4 w-4" />
                    </button>
                    <AnimatePresence>
                      {moreMenuOpen && (
                        <>
                          <div className="fixed inset-0 z-40" onClick={() => setMoreMenuOpen(false)} />
                          <motion.div
                            initial={{ opacity: 0, scale: 0.9, y: -4 }}
                            animate={{ opacity: 1, scale: 1, y: 0 }}
                            exit={{ opacity: 0, scale: 0.95 }}
                            transition={{ duration: 0.15 }}
                            className="absolute top-full right-0 mt-1 z-50 bg-white rounded-xl shadow-lg border border-black/5 py-1 min-w-[120px]"
                          >
                            <button
                              onClick={handleMessage}
                              className="w-full px-4 py-2.5 text-left text-sm flex items-center gap-2 transition-colors text-ink-light hover:bg-black/5 hover:text-ink"
                            >
                              <MessageSquare className="h-4 w-4" />
                              私信作者
                            </button>
                            <button
                              onClick={handleBlock}
                              className={`w-full px-4 py-2.5 text-left text-sm flex items-center gap-2 transition-colors
                                ${isBlocked ? 'text-red-500 hover:bg-red-50' : 'text-ink-light hover:bg-black/5 hover:text-ink'}`}
                            >
                              <Ban className="h-4 w-4" />
                              {isBlocked ? '取消拉黑' : '拉黑作者'}
                            </button>
                          </motion.div>
                        </>
                      )}
                    </AnimatePresence>
                  </div>
                )}
              </div>
            </header>

            {post.coverImage && (
              <div className="relative mb-16 rounded-3xl overflow-hidden shadow-sm">
                <img src={post.coverImage} alt={post.title} className="w-full aspect-[21/9] object-cover" />
              </div>
            )}

            <div className="prose prose-slate max-w-none prose-headings:font-bold prose-a:text-accent hover:prose-a:text-accent/80 prose-li:marker:text-ink-light prose-h1:text-3xl prose-h2:text-2xl prose-h3:text-xl">
              {post.summary && (
                <p className="font-serif text-xl leading-relaxed text-ink-light mb-8">{post.summary}</p>
              )}
              <div
                className="text-ink/90 leading-relaxed space-y-6 break-words"
                dangerouslySetInnerHTML={{ __html: htmlContent }}
              />
            </div>

            {post.tags && post.tags.length > 0 && (
              <div className="mt-12 pt-8 border-t border-black/5 flex flex-wrap gap-2">
                {post.tags.map(tag => (
                  <span
                    key={tag}
                    className="px-4 py-2 bg-black/5 rounded-full text-sm font-medium text-ink-light hover:text-ink hover:bg-black/10 transition-colors cursor-pointer"
                  >
                    #{tag}
                  </span>
                ))}
              </div>
            )}

            <div className="flex lg:hidden justify-center gap-8 mt-12 pt-8 border-t border-black/5">
              <button onClick={handleLike} className="flex flex-col items-center gap-1">
                <Heart className={`h-5 w-5 transition-colors ${isLiked ? 'text-red-500 fill-current' : 'text-ink-light'}`} />
                <span className={`text-[11px] font-medium ${isLiked ? 'text-red-500' : 'text-ink-light'}`}>{formatCount(likeCount)}</span>
              </button>
              <button onClick={handleSave} className="flex flex-col items-center gap-1">
                <Bookmark className={`h-5 w-5 transition-colors ${isSaved ? 'text-amber-500 fill-current' : 'text-ink-light'}`} />
                <span className={`text-[11px] font-medium ${isSaved ? 'text-amber-500' : 'text-ink-light'}`}>{formatCount(saveCount)}</span>
              </button>
              <button onClick={() => setDrawerOpen(true)} className="flex flex-col items-center gap-1">
                <MessageCircle className="h-5 w-5 text-ink-light" />
                <span className="text-[11px] font-medium text-ink-light">{formatCount(commentCount)}</span>
              </button>
              <button onClick={handleShare} className="flex flex-col items-center gap-1">
                <Share2 className="h-5 w-5 text-ink-light" />
              </button>
            </div>
          </motion.article>
        </motion.div>

        <AnimatePresence>
          {showBackToTop && (
            <motion.button
              initial={{ opacity: 0, scale: 0.8 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.8 }}
              onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
              className="lg:hidden fixed bottom-28 right-6 p-3.5 rounded-full bg-white shadow-[0_4px_20px_-4px_rgba(0,0,0,0.15)] text-ink-light z-50 flex items-center justify-center"
              aria-label="Back to Top"
            >
              <ArrowUp className="w-5 h-5" />
            </motion.button>
          )}
        </AnimatePresence>
      </div>
    </>
  );
}
