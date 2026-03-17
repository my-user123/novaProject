import { useState, useEffect, useRef } from 'react';
import { PostCard } from './PostCard';
import { motion, AnimatePresence } from 'motion/react';
import { useAuth } from '../context/AuthContext';
import { Link, useSearchParams } from 'react-router-dom';
import { articleApi } from '../api/article';
import { useCategories } from '../context/CategoryContext';
import { ArticleFeedItem, BlogPost } from '../types';

function mapFeedItemToPost(item: ArticleFeedItem): BlogPost {
  return {
    id: item.id,
    title: item.title,
    content: '',
    summary: item.summary,
    status: 1,
    createTime: item.createTime,
    updateTime: item.createTime,
    authorId: item.authorId,
    authorName: item.authorName,
    authorAvatar: item.authorAvatar,
    categoryId: item.categoryId,
    categoryName: item.categoryName,
    coverImage: item.coverUrl,
    coverUrl: item.coverUrl,
    readTime: item.readTime,
  };
}

const MAX_GUEST_LOADS = 3;      // 未登录：最多静默加载 3 次，第 4 次触底显示登录墙
const SCROLL_THRESHOLD = 300;  // 距底部多少 px 时触发加载
const BACK_TOP_THRESHOLD = 500; // 滚动超过多少 px 显示回顶按钮

// ─── 回到顶部按钮 ────────────────────────────────────────────────
function BackToTopButton() {
  const [visible, setVisible] = useState(false);
  useEffect(() => {
    const fn = () => setVisible(window.scrollY > BACK_TOP_THRESHOLD);
    window.addEventListener('scroll', fn, { passive: true });
    return () => window.removeEventListener('scroll', fn);
  }, []);
  return (
    <AnimatePresence>
      {visible && (
        <motion.button
          key="btt"
          initial={{ opacity: 0, y: 20, scale: 0.85 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          exit={{ opacity: 0, y: 16, scale: 0.85 }}
          transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
          onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
          aria-label="回到顶部"
          className="fixed bottom-8 right-8 z-50 flex h-12 w-12 items-center justify-center rounded-full
                     bg-ink/90 text-white shadow-lg backdrop-blur-sm
                     hover:bg-ink hover:-translate-y-1 active:scale-90 transition-all duration-200"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2.5}
            strokeLinecap="round" strokeLinejoin="round" className="h-5 w-5">
            <polyline points="18 15 12 9 6 15" />
          </svg>
        </motion.button>
      )}
    </AnimatePresence>
  );
}

// ─── 主组件 ──────────────────────────────────────────────────────
export function Home() {
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const categoryIdParam = searchParams.get('categoryId');
  const keywordParam = searchParams.get('keyword');
  const { categories } = useCategories();

  const [articles, setArticles] = useState<BlogPost[]>([]);
  const [selectedCat, setSelectedCat] = useState<number | null>(
    categoryIdParam ? Number(categoryIdParam) : null
  );
  const [loading, setLoading] = useState(false);
  const [hasMore, setHasMore] = useState(true);
  const [showLoginWall, setShowLoginWall] = useState(false);

  // 所有请求相关的可变值放 ref，让 scroll handler 读到最新值
  const cursorScoreRef = useRef<number | null>(null);
  const cursorIdRef = useRef<number | null>(null);
  const loadingRef = useRef(false);
  const hasMoreRef = useRef(true);
  const guestLoadCount = useRef(0);      // 已静默加载次数（不含首次）
  const wallShown = useRef(false);  // 登录墙已显示过，不再重复

  // ── 请求函数 ──────────────────────────────────────────────────
  const fetchArticles = (isReset: boolean, cat: number | null, kw: string | null) => {
    if (loadingRef.current) return;
    loadingRef.current = true;
    setLoading(true);

    const size = isReset ? 10 : 9;
    articleApi
      .list({
        categoryId: cat ?? null,
        searchText: kw ?? null,
        cursorScore: isReset ? null : cursorScoreRef.current,
        cursorId: isReset ? null : cursorIdRef.current,
        size,
      })
      .then((res) => {
        const rawList = res.data?.list || [];
        const list: BlogPost[] = Array.isArray(rawList) ? rawList.map(mapFeedItemToPost) : [];
        const nextScore: number | null = res.data?.nextCursorScore ?? null;
        const nextId: number | null = res.data?.nextCursorId ?? null;

        if (isReset) {
          setArticles(list);
          guestLoadCount.current = 0;
          wallShown.current = false;
          setShowLoginWall(false);
        } else {
          setArticles((prev) => [...prev, ...list]);
          guestLoadCount.current += 1;
        }

        cursorScoreRef.current = nextScore;
        cursorIdRef.current = nextId;

        const more = list.length > 0 && (nextScore !== null || list.length >= size);
        hasMoreRef.current = more;
        setHasMore(more);

        // 未登录且后端告知没有更多了 → 弹出登录墙（延迟一帧，让文章先渲染完，动画才能被看到）
        if (!more && !user && !wallShown.current) {
          wallShown.current = true;
          setTimeout(() => setShowLoginWall(true), 300);
        }
      })
      .catch(() => {
        if (isReset) setArticles([]);
        hasMoreRef.current = false;
        setHasMore(false);
      })
      .finally(() => {
        loadingRef.current = false;
        setLoading(false);
      });
  };

  // ── 初始加载 / 分类 / 关键词切换 ───────────────────────────────────────
  useEffect(() => {
    // 搜索模式下分类切换是本地过滤，不重新请求
    if (keywordParam && selectedCat !== null) return;
    cursorScoreRef.current = null;
    cursorIdRef.current = null;
    hasMoreRef.current = true;
    setHasMore(true);
    setShowLoginWall(false);
    wallShown.current = false;
    guestLoadCount.current = 0;
    setArticles([]);
    fetchArticles(true, keywordParam ? null : selectedCat, keywordParam);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedCat, keywordParam]);

  // ── Scroll 监听：接近底部时触发 ───────────────────────────────
  useEffect(() => {
    const handleScroll = () => {
      if (loadingRef.current) return;

      const distanceToBottom =
        document.documentElement.scrollHeight -
        window.scrollY -
        window.innerHeight;

      if (distanceToBottom > SCROLL_THRESHOLD) return;

      // 条件一：未登录 + 已到加载次数上限
      // 条件二：未登录 + 后端没有更多内容了
      if (!user && (guestLoadCount.current >= MAX_GUEST_LOADS || !hasMoreRef.current)) {
        if (!wallShown.current) {
          wallShown.current = true;
          setShowLoginWall(true);
        }
        return;
      }

      if (!hasMoreRef.current) return;  // 已登录但没有更多了

      fetchArticles(false, selectedCat, keywordParam);
    };

    window.addEventListener('scroll', handleScroll, { passive: true });
    return () => window.removeEventListener('scroll', handleScroll);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [user, selectedCat, keywordParam]);

  // ── 分类 URL 变化同步 ─────────────────────────────────────────
  useEffect(() => {
    setSelectedCat(categoryIdParam ? Number(categoryIdParam) : null);
  }, [categoryIdParam]);

  const handleCatChange = (catId: number | null) => {
    if (catId) setSearchParams({ categoryId: String(catId) });
    else setSearchParams({});
  };

  const featuredPost = articles[0];
  const gridPosts = articles.slice(1);

  // 搜索模式下：从结果中提取分类，本地筛选
  const searchCategories = keywordParam
    ? Array.from(
        new Map(articles.map(a => [a.categoryId, a.categoryName])).entries()
      ).map(([id, name]) => ({ id, name }))
    : [];
  const filteredArticles = keywordParam && selectedCat
    ? articles.filter(a => a.categoryId === selectedCat)
    : articles;

  return (
    <>
      <BackToTopButton />

      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-12">
        {/* 头部标语或搜索结果展示 */}
        {keywordParam ? (
          <motion.section
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.6 }}
            className="mb-12"
          >
            <div className="flex items-center gap-4 mb-2">
              <h1 className="font-serif text-3xl md:text-4xl font-bold tracking-tight text-ink">
                搜索结果
              </h1>
              <span className="text-ink-light bg-black/5 px-3 py-1 rounded-full text-sm">
                "{keywordParam}"
              </span>
            </div>
            <p className="text-ink-light">找到了相关文章</p>
          </motion.section>
        ) : (
          <motion.section
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.6 }}
            className="mb-12 text-center"
          >
            <h1 className="font-serif text-5xl md:text-7xl font-bold tracking-tight text-ink mb-6">
              启发灵感的故事。
            </h1>
            <p className="mx-auto max-w-2xl text-lg text-ink-light">
              精选来自我们社区的作家、思想家和创作者的观点、想法与故事。
            </p>
          </motion.section>
        )}

        {/* 分类筛选 */}
        {keywordParam ? (
          searchCategories.length > 1 && (
            <div className="flex flex-wrap gap-2 mb-10">
              <button
                onClick={() => setSelectedCat(null)}
                className={`px-4 py-1.5 rounded-full text-sm font-medium transition-colors ${!selectedCat ? 'bg-ink text-white' : 'bg-black/5 text-ink-light hover:bg-black/10 hover:text-ink'}`}
              >
                全部
              </button>
              {searchCategories.map((cat) => (
                <button
                  key={cat.id}
                  onClick={() => setSelectedCat(cat.id)}
                  className={`px-4 py-1.5 rounded-full text-sm font-medium transition-colors ${selectedCat === cat.id ? 'bg-ink text-white' : 'bg-black/5 text-ink-light hover:bg-black/10 hover:text-ink'}`}
                >
                  {cat.name}
                </button>
              ))}
            </div>
          )
        ) : (
          categories.length > 0 && (
            <div className="flex flex-wrap gap-2 mb-10 justify-center">
              <button
                onClick={() => handleCatChange(null)}
                className={`px-4 py-1.5 rounded-full text-sm font-medium transition-colors ${!selectedCat ? 'bg-ink text-white' : 'bg-black/5 text-ink-light hover:bg-black/10 hover:text-ink'}`}
              >
                全部
              </button>
              {categories.map((cat) => (
                <button
                  key={cat.id}
                  onClick={() => handleCatChange(cat.id)}
                  className={`px-4 py-1.5 rounded-full text-sm font-medium transition-colors ${selectedCat === cat.id ? 'bg-ink text-white' : 'bg-black/5 text-ink-light hover:bg-black/10 hover:text-ink'}`}
                >
                  {cat.name}
                </button>
              ))}
            </div>
          )
        )}

        {/* 首次加载中 */}
        {loading && articles.length === 0 ? (
          <div className="flex justify-center py-20">
            <div className="h-8 w-8 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
          </div>
        ) : articles.length === 0 ? (
          <div className="text-center py-20">
            <p className="text-ink-light text-lg mb-4">暂时还没有文章</p>
            {user && (
              <Link to="/write" className="inline-flex items-center gap-2 rounded-full bg-ink px-6 py-3 text-sm font-medium text-white hover:bg-ink/90 transition-colors">
                ✏️ 来写第一篇
              </Link>
            )}
          </div>
        ) : (
          <>
            {featuredPost && !keywordParam && (
              <section className="mb-16">
                <div className="mb-6">
                  <h2 className="font-serif text-2xl font-bold text-ink">精选文章</h2>
                </div>
                <PostCard post={featuredPost} featured />
              </section>
            )}

            {(gridPosts.length > 0 || (keywordParam && articles.length > 0)) && (
              <section>
                {!keywordParam && (
                  <div className="mb-6">
                    <h2 className="font-serif text-2xl font-bold text-ink">最新发布</h2>
                  </div>
                )}
                <div className="grid grid-cols-1 gap-x-10 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
                  {(keywordParam ? filteredArticles : gridPosts).map((post) => (
                    <PostCard key={post.id} post={post} />
                  ))}
                </div>
              </section>
            )}

            {/* 加载中 spinner */}
            {loading && (
              <div className="flex justify-center py-10">
                <div className="h-6 w-6 animate-spin rounded-full border-2 border-black/10 border-t-ink" />
              </div>
            )}

            {/* 软登录墙 */}
            <AnimatePresence>
              {showLoginWall && !user && (
                <motion.section
                  key="login-wall"
                  initial={{ opacity: 0, y: 100, scale: 0.95 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: 0.65, ease: [0.22, 1, 0.36, 1] }}
                  className="relative mt-16 mb-12 overflow-hidden rounded-[2.5rem] bg-ink py-32 text-center shadow-2xl"
                >
                  <motion.div className="absolute -top-32 -left-32 h-96 w-96 rounded-full bg-accent/30 blur-[120px]"
                    animate={{ scale: [1, 1.15, 1], opacity: [0.3, 0.5, 0.3] }}
                    transition={{ duration: 4, repeat: Infinity, ease: 'easeInOut' }}
                  />
                  <motion.div className="absolute -bottom-32 -right-32 h-96 w-96 rounded-full bg-blue-500/25 blur-[120px]"
                    animate={{ scale: [1, 1.2, 1], opacity: [0.25, 0.45, 0.25] }}
                    transition={{ duration: 5, repeat: Infinity, ease: 'easeInOut', delay: 1 }}
                  />
                  <div className="pointer-events-none absolute inset-0 rounded-[2.5rem] ring-1 ring-white/10" />

                  <div className="relative z-10 flex flex-col items-center justify-center px-4">
                    <motion.p initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }}
                      transition={{ delay: 0.15 }}
                      className="text-white/50 text-xs font-semibold tracking-[0.2em] uppercase mb-5"
                    >你已经看了不少了 👀</motion.p>

                    <motion.h2 initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }}
                      transition={{ delay: 0.25, ease: [0.22, 1, 0.36, 1] }}
                      className="font-serif text-4xl md:text-5xl font-bold text-white mb-5"
                    >解锁无限阅读</motion.h2>

                    <motion.p initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }}
                      transition={{ delay: 0.35 }}
                      className="mx-auto max-w-md text-white/60 mb-10 text-base leading-relaxed"
                    >登录 Nova，畅享无限内容，与创作者互动，收藏你喜爱的文章。</motion.p>

                    <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }}
                      transition={{ delay: 0.45 }}
                      className="flex gap-4 flex-wrap justify-center"
                    >
                      <Link to="/register"
                        className="rounded-full bg-white px-10 py-3.5 font-semibold text-ink text-sm
                                   hover:bg-white/90 transition-all duration-300
                                   shadow-[0_0_40px_rgba(255,255,255,0.15)] hover:shadow-[0_0_60px_rgba(255,255,255,0.35)]
                                   hover:-translate-y-1 active:scale-95"
                      >免费注册</Link>
                      <Link to="/login"
                        className="rounded-full border border-white/20 bg-white/5 backdrop-blur-sm
                                   px-10 py-3.5 font-semibold text-white text-sm
                                   hover:bg-white/15 hover:border-white/40
                                   transition-all duration-300 hover:-translate-y-1 active:scale-95"
                      >已有账号？登录</Link>
                    </motion.div>
                  </div>
                </motion.section>
              )}
            </AnimatePresence>

            {/* 已登录到底提示 */}
            {user && !hasMore && articles.length > 0 && (
              <p className="text-center text-ink-light/50 text-sm py-12">— 已经到底啦 —</p>
            )}
          </>
        )}
      </div>
    </>
  );
}
