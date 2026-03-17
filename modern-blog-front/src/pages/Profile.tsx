import { useState, useEffect, useCallback } from 'react';
import { useAuth } from '../context/AuthContext';
import { articleApi } from '../api/article';
import { workspaceApi } from '../api/workspace';
import { favoriteApi } from '../api/favorite';
import { userApi } from '../api/user';
import { PostCard } from '../components/PostCard';
import { motion, AnimatePresence } from 'motion/react';
import { Settings, Bookmark, FileText, ArrowLeft, BookOpen, PenLine, Globe, Lock, MessageSquare } from 'lucide-react';
import { useNavigate, Link, useParams } from 'react-router-dom';
import { BlogPost } from '../types';

type Tab = 'posts' | 'saved' | 'workspaces' | 'drafts' | 'private';

interface UserProfile {
  id: number;
  username: string;
  avatar: string;
  bio: string;
  articleCount: number;
  likeReceivedCount: number;
  followingCount: number;
  fansCount: number;
  mutualFollowCount: number;
  // 仅自己可见
  privateArticleCount?: number;
  draftArticleCount?: number;
}

/** 将后端 ProfileSimpleArticleVO 转为前端 BlogPost */
function transformArticle(a: any, profile?: UserProfile | null): BlogPost {
  return {
    id: a.id,
    title: a.title,
    content: '',
    summary: a.summary,
    status: 1,
    isTop: a.isTop || 0,
    createTime: a.createTime,
    updateTime: a.createTime,
    authorId: a.authorId,
    authorName: profile?.username,
    authorAvatar: profile?.avatar,
    categoryId: a.categoryId,
    workspaceId: a.workspaceId ?? null,
    categoryName: a.categoryName,
    coverImage: a.coverUrl,
    readTime: a.readTime,
    stat: {
      viewCount: a.viewCount || 0,
      likeCount: a.likeCount || 0,
      favoriteCount: a.collectCount || 0,
      commentCount: a.commentCount || 0,
      hotScore: 0,
    },
  };
}

interface Workspace {
  id: number;
  name: string;
  description?: string;
  coverUrl?: string;
  isPublic: number;
  articleCount?: number;
}

interface FavoriteFolder {
  id: number;
  name: string;
  itemCount?: number;
}

function AvatarPlaceholder({ name, size = 128 }: { name?: string; size?: number }) {
  return (
    <div
      className="rounded-full bg-gradient-to-br from-slate-100 to-slate-200 flex items-center justify-center font-bold text-slate-400 ring-4 ring-paper flex-shrink-0"
      style={{ width: size, height: size, fontSize: size * 0.35 }}
    >
      {name?.[0]?.toUpperCase() || '?'}
    </div>
  );
}

export function Profile() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { id: profileId } = useParams<{ id: string }>();

  // 如果没有 id 参数（/profile/me 路由），说明是自己看自己
  const isOwn = !profileId || (user && String(user.id) === String(profileId));
  // 实际用于数据请求的用户 ID
  const resolvedUserId = profileId || (user ? String(user.id) : undefined);
  const [activeTab, setActiveTab] = useState<Tab>('posts');

  const [profileUser, setProfileUser] = useState<UserProfile | null>(null);
  const [profileLoading, setProfileLoading] = useState(true);

  const [posts, setPosts] = useState<BlogPost[]>([]);
  const [workspaces, setWorkspaces] = useState<Workspace[]>([]);
  const [folders, setFolders] = useState<FavoriteFolder[]>([]);
  const [selectedFolderId, setSelectedFolderId] = useState<number | null>(null);
  const [selectedFolderName, setSelectedFolderName] = useState('');
  const [folderArticles, setFolderArticles] = useState<BlogPost[]>([]);
  const [postsLoading, setPostsLoading] = useState(false);
  const [workspacesLoading, setWorkspacesLoading] = useState(false);
  const [workspacesFetched, setWorkspacesFetched] = useState(false);
  const [foldersLoading, setFoldersLoading] = useState(false);
  const [foldersFetched, setFoldersFetched] = useState(false);
  const [folderArticlesLoading, setFolderArticlesLoading] = useState(false);
  const [isFollowing, setIsFollowing] = useState(false);
  const [selectedWorkspaceId, setSelectedWorkspaceId] = useState<number | null>(null);

  // 文章分页（页码模式，对应后端 pageNum/pageSize/total/pages）
  const [hasMore, setHasMore] = useState(false);
  const [currentPage, setCurrentPage] = useState(1);
  const PAGE_SIZE = 20;

  // 自己专属标签页
  const [drafts, setDrafts] = useState<BlogPost[]>([]);
  const [draftsLoading, setDraftsLoading] = useState(false);
  const [draftsFetched, setDraftsFetched] = useState(false);
  const [privatePosts, setPrivatePosts] = useState<BlogPost[]>([]);
  const [privateLoading, setPrivateLoading] = useState(false);
  const [privateFetched, setPrivateFetched] = useState(false);

  /** 通过 profile 接口获取用户资料 + 文章列表 */
  const fetchProfile = useCallback((pageNum: number, append = false) => {
    if (!append) setProfileLoading(true);
    setPostsLoading(true);

    const req = profileId
      ? userApi.getProfile(profileId, pageNum, PAGE_SIZE)
      : userApi.getMyProfile(pageNum, PAGE_SIZE);

    req.then(res => {
      const data = res.data;
      setProfileUser(data);
      const articles = (data.articleList || []).map((a: any) => transformArticle(a, data));
      setPosts(prev => append ? [...prev, ...articles] : articles);
      setCurrentPage(data.current ?? pageNum);
      setHasMore((data.current ?? pageNum) < (data.pages ?? 1));
    }).catch(() => {
      if (!append) { setProfileUser(null); setPosts([]); }
      setHasMore(false);
    }).finally(() => {
      setProfileLoading(false);
      setPostsLoading(false);
    });
  }, [profileId, PAGE_SIZE]);

  // 首次加载
  useEffect(() => {
    fetchProfile(1);
  }, [fetchProfile]);

  // 加载专栏（惰加载）
  const fetchWorkspaces = () => {
    if (!resolvedUserId) return;
    setWorkspacesLoading(true);
    const fetcher = isOwn ? workspaceApi.myList() : workspaceApi.userList(Number(resolvedUserId));
    fetcher
      .then(res => { setWorkspaces(res.data || []); setWorkspacesFetched(true); })
      .catch(() => setWorkspaces([]))
      .finally(() => setWorkspacesLoading(false));
  };

  // 加载收藏夹（惰加载，仅自己）
  const fetchFolders = () => {
    if (!isOwn) return;
    setFoldersLoading(true);
    favoriteApi.myFolders()
      .then(res => { setFolders(res.data || []); setFoldersFetched(true); })
      .catch(() => setFolders([]))
      .finally(() => setFoldersLoading(false));
  };

  /**
   * 打开收藏夹并加载其下文章列表。
   */
  const openFolder = async (folderId: number, folderName: string) => {
    setSelectedFolderId(folderId);
    setSelectedFolderName(folderName);
    setFolderArticlesLoading(true);
    try {
      const res = await favoriteApi.folderArticles(folderId);
      const list = (res.data || []).map((a: any) => transformArticle(a, profileUser));
      setFolderArticles(list);
    } catch {
      setFolderArticles([]);
    } finally {
      setFolderArticlesLoading(false);
    }
  };

  // 所有 Tab 统一由 handleTabChange 控制，惰加载
  const handleTabChange = (tab: Tab) => {
    setActiveTab(tab);
    // 切换标签时清空“专栏文章筛选”状态，避免影响其它列表。
    if (tab !== 'posts') {
      setSelectedWorkspaceId(null);
    }
    if (tab !== 'saved') {
      setSelectedFolderId(null);
      setSelectedFolderName('');
      setFolderArticles([]);
    }
    if (tab === 'workspaces' && !workspacesFetched) {
      fetchWorkspaces();
    }
    if (tab === 'saved' && !foldersFetched && isOwn) {
      fetchFolders();
    }
    if (tab === 'drafts' && !draftsFetched && isOwn) {
      setDraftsLoading(true);
      articleApi.myDrafts({ pageNum: 1, pageSize: 20 })
        .then(res => {
          const list = (res.data?.articleList || []).map((a: any) => transformArticle(a, profileUser));
          setDrafts(list);
          setDraftsFetched(true);
        })
        .catch(() => setDrafts([]))
        .finally(() => setDraftsLoading(false));
    }
    if (tab === 'private' && !privateFetched && isOwn) {
      setPrivateLoading(true);
      articleApi.myPrivate({ pageNum: 1, pageSize: 20 })
        .then(res => {
          const list = (res.data?.articleList || []).map((a: any) => transformArticle(a, profileUser));
          setPrivatePosts(list);
          setPrivateFetched(true);
        })
        .catch(() => setPrivatePosts([]))
        .finally(() => setPrivateLoading(false));
    }
  };

  // 获取是否关注（看别人主页时）
  useEffect(() => {
    if (isOwn || !user || !resolvedUserId) return;
    userApi.relation(Number(resolvedUserId))
      .then(res => setIsFollowing(res.data.isFollowing))
      .catch(() => { });
  }, [resolvedUserId, user, isOwn]);

  const handleFollow = async () => {
    if (!user || !resolvedUserId) return;
    try {
      if (isFollowing) {
        await userApi.unfollow(Number(resolvedUserId));
      } else {
        await userApi.follow(Number(resolvedUserId));
      }
      setIsFollowing(!isFollowing);
    } catch {
      // ignore
    }
  };

  const handleMessage = () => {
    if (!user || !resolvedUserId) return;
    navigate(`/messages?user=${resolvedUserId}`);
  };

  // 未登录且访问自己主页（/profile/me 没有 profileId，需要登录）
  if (!user && !profileId) { navigate('/login'); return null; }

  // 如果正在加载最重要的基础信息
  if (profileLoading) {
    return (
      <div className="mx-auto max-w-5xl px-4 sm:px-6 lg:px-8 py-12 flex justify-center py-20">
        <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
      </div>
    );
  }

  const displayName = profileUser ? profileUser.username : (isOwn ? user!.username : `用户 #${resolvedUserId}`);
  const displayAvatar = profileUser ? profileUser.avatar : (isOwn ? user!.avatar : undefined);
  const displayBio = profileUser ? profileUser.bio : undefined;

  const tabs: { key: Tab; label: string; icon: React.ReactNode }[] = [
    { key: 'posts', label: '文章', icon: <FileText className="w-4 h-4" /> },
    { key: 'workspaces', label: '专栏', icon: <BookOpen className="w-4 h-4" /> },
    ...(isOwn ? [
      { key: 'saved' as Tab, label: '收藏夹', icon: <Bookmark className="w-4 h-4" /> },
      { key: 'private' as Tab, label: '私密作品', icon: <Lock className="w-4 h-4" /> },
      { key: 'drafts' as Tab, label: '草稿箱', icon: <PenLine className="w-4 h-4" /> },
    ] : []),
  ];

  const displayedPosts = selectedWorkspaceId == null
    ? posts
    : posts.filter(post => Number(post.workspaceId) === selectedWorkspaceId);

  return (
    <div className="mx-auto max-w-5xl px-4 sm:px-6 lg:px-8 py-12">
      <button
        onClick={() => navigate(-1)}
        className="mb-8 flex items-center gap-2 text-sm font-medium text-ink-light hover:text-ink transition-colors"
      >
        <ArrowLeft className="w-4 h-4" /> 返回
      </button>

      {/* 个人资料头部 */}
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        className="bg-white rounded-3xl p-8 sm:p-12 shadow-sm border border-black/5 mb-12 flex flex-col md:flex-row items-center md:items-start gap-8"
      >
        {displayAvatar
          ? <img src={displayAvatar} alt={displayName} className="w-32 h-32 rounded-full object-cover ring-4 ring-paper flex-shrink-0" />
          : <AvatarPlaceholder name={displayName} size={128} />
        }
        <div className="flex-1 min-w-0 text-center md:text-left">
          <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 mb-4">
            <div>
              <h1 className="font-serif text-3xl font-bold text-ink">{displayName}</h1>
              {isOwn && user!.role === 0 && (
                <p className="text-accent text-sm font-medium mt-1">管理员</p>
              )}
              {displayBio && <p className="text-ink-light text-sm mt-2 max-w-lg">{displayBio}</p>}
            </div>
            <div className="flex items-center gap-2 flex-shrink-0">
              {isOwn ? (
                <button className="flex items-center gap-2 rounded-full border border-black/10 px-5 py-2 text-sm font-medium text-ink hover:bg-black/5 transition-colors">
                  <Settings className="w-4 h-4" /> 编辑资料
                </button>
              ) : user ? (
                <>
                  <button
                    onClick={handleMessage}
                    className="flex items-center justify-center h-9 w-9 rounded-full border border-black/10 text-ink-light hover:text-ink hover:bg-black/5 transition-colors"
                  >
                    <MessageSquare className="w-4 h-4" />
                  </button>
                  <button
                    onClick={handleFollow}
                    className={`flex items-center gap-2 rounded-full px-5 py-2 text-sm font-medium transition-colors
                      ${isFollowing ? 'border border-black/10 bg-transparent text-ink hover:bg-black/5' : 'bg-ink text-white hover:bg-ink/90'}`}
                  >
                    {isFollowing ? '✓ 已关注' : '+ 关注'}
                  </button>
                </>
              ) : null}
            </div>
          </div>

          {/* 统计数字 */}
          <div className="flex flex-wrap items-center justify-center md:justify-start gap-4 sm:gap-8 text-sm mt-4 md:mt-0">
            <div className="flex flex-col items-center md:items-start">
              <span className="font-bold text-ink text-xl">{profileUser ? profileUser.articleCount : 0}</span>
              <span className="text-ink-light mt-0.5">文章</span>
            </div>
            <div className="flex flex-col items-center md:items-start">
              <span className="font-bold text-ink text-xl">{profileUser ? profileUser.likeReceivedCount : 0}</span>
              <span className="text-ink-light mt-0.5">获赞</span>
            </div>
            <div className="flex flex-col items-center md:items-start">
              <span className="font-bold text-ink text-xl">{profileUser ? profileUser.followingCount : 0}</span>
              <span className="text-ink-light mt-0.5">关注</span>
            </div>
            <div className="flex flex-col items-center md:items-start">
              <span className="font-bold text-ink text-xl">{profileUser ? profileUser.fansCount : 0}</span>
              <span className="text-ink-light mt-0.5">粉丝</span>
            </div>
            {profileUser && profileUser.mutualFollowCount > 0 && (
              <div className="flex flex-col items-center md:items-start">
                <span className="font-bold text-ink text-xl">{profileUser.mutualFollowCount}</span>
                <span className="text-ink-light mt-0.5">互关</span>
              </div>
            )}
          </div>
        </div>
      </motion.div>

      {/* 标签页导航 */}
      <div className="flex items-center gap-6 border-b border-black/5 mb-10">
        {tabs.map(t => (
          <button
            key={t.key}
            onClick={() => handleTabChange(t.key)}
            className={`flex items-center gap-2 pb-4 text-sm font-medium transition-colors relative ${activeTab === t.key ? 'text-ink' : 'text-ink-light hover:text-ink'}`}
          >
            {t.icon} {t.label}
            {activeTab === t.key && (
              <motion.div layoutId="profileTab" className="absolute bottom-0 left-0 right-0 h-0.5 bg-ink" />
            )}
          </button>
        ))}
      </div>

      <AnimatePresence mode="wait">
        {/* 文章 Tab */}
        {activeTab === 'posts' && (
          <motion.div key="posts" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
            {postsLoading ? (
              <div className="flex justify-center py-20">
                <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
              </div>
            ) : displayedPosts.length === 0 ? (
              <div className="text-center py-20">
                <p className="text-ink-light mb-4">
                  {selectedWorkspaceId == null ? '还没有发布文章' : '该专栏下暂无文章'}
                </p>
                {isOwn && (
                  <Link to="/write" className="inline-flex items-center gap-2 rounded-full bg-ink px-6 py-3 text-sm font-medium text-white hover:bg-ink/90 transition-colors">
                    ✏️ 写第一篇文章
                  </Link>
                )}
              </div>
            ) : (
              <>
                {selectedWorkspaceId != null && (
                  <div className="mb-4 flex items-center gap-2">
                    <span className="text-xs text-ink-light">已按专栏筛选</span>
                    <button
                      onClick={() => setSelectedWorkspaceId(null)}
                      className="rounded-full border border-black/10 px-3 py-1 text-xs text-ink-light hover:bg-black/5"
                    >
                      清除筛选
                    </button>
                  </div>
                )}
                <div className="grid grid-cols-1 gap-x-8 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
                  {displayedPosts.map(post => <PostCard key={post.id} post={post} hideAuthor={!!isOwn} />)}
                </div>
                {hasMore && (
                  <div className="mt-12 flex justify-center">
                    <button
                      onClick={() => fetchProfile(currentPage + 1, true)}
                      disabled={postsLoading}
                      className="px-6 py-2 rounded-full border border-black/10 text-sm font-medium hover:bg-black/5 transition-colors disabled:opacity-50"
                    >
                      {postsLoading ? '加载中...' : '加载更多'}
                    </button>
                  </div>
                )}
              </>
            )}
          </motion.div>
        )}

        {/* 专栏 Tab */}
        {activeTab === 'workspaces' && (
          <motion.div key="workspaces" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
            {workspacesLoading ? (
              <div className="flex justify-center py-20">
                <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
              </div>
            ) : workspaces.length === 0 ? (
              <div className="text-center py-20 border-2 border-dashed border-black/5 rounded-3xl">
                <BookOpen className="w-12 h-12 mx-auto text-black/10 mb-4" />
                <p className="text-ink-light mb-4">还没有创建专栏</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
                {workspaces.map(ws => (
                  <div
                    key={ws.id}
                    className="bg-white rounded-2xl border border-black/5 p-6 hover:shadow-md transition-shadow cursor-pointer"
                    onClick={() => {
                      // 点击专栏卡片后切回“文章”并按专栏过滤，文章数据来自后端 profile 接口。
                      setSelectedWorkspaceId(ws.id);
                      setActiveTab('posts');
                      fetchProfile(1, false);
                    }}
                  >
                    <div className="flex items-start justify-between gap-3 mb-3">
                      <h3 className="font-serif text-lg font-bold text-ink leading-tight">{ws.name}</h3>
                      <span className={`flex items-center gap-1 text-xs px-2 py-1 rounded-full flex-shrink-0 ${ws.isPublic === 1 ? 'bg-emerald-50 text-emerald-600' : 'bg-slate-100 text-slate-500'}`}>
                        {ws.isPublic === 1 ? <Globe className="w-3 h-3" /> : <Lock className="w-3 h-3" />}
                        {ws.isPublic === 1 ? '公开' : '私密'}
                      </span>
                    </div>
                    {ws.description && <p className="text-sm text-ink-light line-clamp-2">{ws.description}</p>}
                    {ws.articleCount != null && (
                      <p className="text-xs text-ink-light/60 mt-3">{ws.articleCount} 篇文章</p>
                    )}
                  </div>
                ))}
              </div>
            )}
          </motion.div>
        )}

        {/* 收藏夹 Tab（仅自己） */}
        {activeTab === 'saved' && isOwn && (
          <motion.div key="saved" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
            {foldersLoading ? (
              <div className="flex justify-center py-20">
                <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
              </div>
            ) : folders.length === 0 ? (
              <div className="text-center py-20 border-2 border-dashed border-black/5 rounded-3xl">
                <Bookmark className="w-12 h-12 mx-auto text-black/10 mb-4" />
                <p className="text-ink-light">还没有收藏任何文章</p>
              </div>
            ) : selectedFolderId != null ? (
              <div>
                <div className="mb-5 flex items-center gap-2">
                  <button
                    onClick={() => {
                      setSelectedFolderId(null);
                      setSelectedFolderName('');
                      setFolderArticles([]);
                    }}
                    className="inline-flex items-center gap-1 rounded-full border border-black/10 px-3 py-1 text-xs text-ink-light transition-colors hover:bg-black/5 hover:text-ink"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" />
                    返回收藏夹
                  </button>
                  <span className="text-sm font-semibold text-ink">{selectedFolderName}</span>
                </div>
                {folderArticlesLoading ? (
                  <div className="flex justify-center py-16">
                    <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
                  </div>
                ) : folderArticles.length === 0 ? (
                  <div className="text-center py-20 border-2 border-dashed border-black/5 rounded-3xl">
                    <p className="text-ink-light">这个收藏夹还没有文章</p>
                  </div>
                ) : (
                  <div className="grid grid-cols-1 gap-x-8 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
                    {folderArticles.map(post => <PostCard key={post.id} post={post} />)}
                  </div>
                )}
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
                {folders.map(folder => (
                  <div
                    key={folder.id}
                    onClick={() => void openFolder(folder.id, folder.name)}
                    className="bg-white rounded-2xl border border-black/5 p-6 hover:shadow-md transition-shadow cursor-pointer"
                  >
                    <div className="flex items-center gap-3 mb-2">
                      <div className="w-10 h-10 rounded-xl bg-accent/10 flex items-center justify-center">
                        <Bookmark className="w-5 h-5 text-accent" />
                      </div>
                      <h3 className="font-semibold text-ink">{folder.name}</h3>
                    </div>
                    {folder.itemCount != null && (
                      <p className="text-sm text-ink-light">{folder.itemCount} 篇文章</p>
                    )}
                  </div>
                ))}
              </div>
            )}
          </motion.div>
        )}

        {/* 私密作品 Tab（仅自己） */}
        {activeTab === 'private' && isOwn && (
          <motion.div key="private" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
            {privateLoading ? (
              <div className="flex justify-center py-20">
                <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
              </div>
            ) : privatePosts.length === 0 ? (
              <div className="text-center py-20 border-2 border-dashed border-black/5 rounded-3xl">
                <Lock className="w-12 h-12 mx-auto text-black/10 mb-4" />
                <p className="text-ink-light">暂无私密作品</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-x-8 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
                {privatePosts.map(post => <PostCard key={post.id} post={post} hideAuthor />)}
              </div>
            )}
          </motion.div>
        )}

        {/* 草稿笼 Tab（仅自己） */}
        {activeTab === 'drafts' && isOwn && (
          <motion.div key="drafts" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
            {draftsLoading ? (
              <div className="flex justify-center py-20">
                <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
              </div>
            ) : drafts.length === 0 ? (
              <div className="text-center py-20 border-2 border-dashed border-black/5 rounded-3xl">
                <PenLine className="w-12 h-12 mx-auto text-black/10 mb-4" />
                <p className="text-ink-light mb-4">暂无草稿</p>
                <Link to="/write" className="inline-flex items-center gap-2 rounded-full bg-ink px-6 py-3 text-sm font-medium text-white hover:bg-ink/90 transition-colors">
                  ✏️ 开始写作
                </Link>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-x-8 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
                {drafts.map(post => <PostCard key={post.id} post={post} hideAuthor />)}
              </div>
            )}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}

