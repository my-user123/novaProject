import { Link } from 'react-router-dom';
import { motion } from 'motion/react';
import { BlogPost } from '../types';

interface PostCardProps {
  post: BlogPost;
  featured?: boolean;
  hideAuthor?: boolean;
}

function formatDate(str?: string) {
  if (!str) return '';
  try {
    return new Date(str).toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' });
  } catch { return str; }
}

function AvatarPlaceholder({ name, size = 40 }: { name?: string; size?: number }) {
  return (
    <div
      className="rounded-full bg-gradient-to-br from-slate-200 to-slate-300 flex items-center justify-center font-medium text-slate-600 ring-2 ring-white flex-shrink-0"
      style={{ width: size, height: size, fontSize: size * 0.35 }}
    >
      {name?.[0]?.toUpperCase() || '?'}
    </div>
  );
}

export function PostCard({ post, featured = false, hideAuthor = false }: PostCardProps) {
  const formattedDate = formatDate(post.createTime);
  const coverImage = post.coverImage || post.coverUrl;

  if (featured) {
    return (
      <motion.article
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5 }}
        whileHover={{ y: -6, boxShadow: '0 20px 48px -8px rgba(0,0,0,0.14)' }}
        className="group relative flex flex-col md:flex-row gap-8 overflow-hidden rounded-3xl bg-white p-4 shadow-sm transition-shadow"
        style={{ willChange: 'transform' }}
      >
        {/* 封面图 — overflow hidden 限制图片缩放不溢出 */}
        <Link to={`/post/${post.id}`} className="block md:w-1/2 overflow-hidden rounded-2xl bg-slate-100 flex-shrink-0">
          {coverImage ? (
            <img
              src={coverImage}
              alt={post.title}
              className="h-64 md:h-full w-full object-cover transition-transform duration-500 ease-out group-hover:scale-[1.05]"
            />
          ) : (
            <div className="h-64 md:h-full w-full bg-gradient-to-br from-slate-100 to-slate-200 flex items-center justify-center transition-transform duration-500 ease-out group-hover:scale-[1.03]">
              <span className="text-6xl opacity-20">📝</span>
            </div>
          )}
        </Link>

        <div className="flex flex-1 flex-col justify-center py-4 md:py-8 pr-4 md:pr-8">
          <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-accent mb-4">
            <span>{post.categoryName || '未分类'}</span>
            {post.readTime && (
              <>
                <span className="text-ink-light/40">·</span>
                <span className="text-ink-light normal-case tracking-normal font-normal">{post.readTime} 分钟阅读</span>
              </>
            )}
          </div>
          <Link to={`/post/${post.id}`}>
            <h2 className="font-serif text-3xl md:text-4xl font-bold text-ink leading-tight mb-4 group-hover:text-accent transition-colors duration-200">
              {post.title}
            </h2>
          </Link>
          <p className="text-ink-light line-clamp-3 mb-6 text-base md:text-lg leading-relaxed">
            {post.summary || (post.content ? post.content.replace(/<[^>]+>/g, '').slice(0, 150) + '...' : null)}
          </p>
          <div className="mt-auto flex items-center gap-3">
            {!hideAuthor && (
              <>
                <Link to={`/profile/${post.authorId}`} className="hover:opacity-80 transition-opacity flex-shrink-0">
                  {post.authorAvatar
                    ? <img src={post.authorAvatar} alt={post.authorName} className="h-10 w-10 rounded-full object-cover ring-2 ring-white" />
                    : <AvatarPlaceholder name={post.authorName} size={40} />
                  }
                </Link>
                <div>
                  <Link to={`/profile/${post.authorId}`} className="text-sm font-semibold text-ink hover:text-accent transition-colors">{post.authorName || '匿名'}</Link>
                  <p className="text-xs text-ink-light">{formattedDate}</p>
                </div>
              </>
            )}
            {hideAuthor && (
              <p className="text-xs text-ink-light">{formattedDate}</p>
            )}
            {post.stat && (
              <div className="ml-auto flex items-center gap-3 text-xs text-ink-light">
                <span>👁 {post.stat.viewCount}</span>
                <span>❤️ {post.stat.likeCount}</span>
              </div>
            )}
          </div>
        </div>
      </motion.article>
    );
  }

  // ─── 普通卡片 ───
  return (
    <motion.article
      initial={{ opacity: 0, y: 20 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true }}
      transition={{ duration: 0.45 }}
      whileHover={{ y: -6, boxShadow: '0 16px 40px -8px rgba(0,0,0,0.12)' }}
      className="group flex flex-col gap-4 rounded-2xl bg-white p-3 shadow-none transition-shadow cursor-pointer"
      style={{ willChange: 'transform' }}
    >
      {/* 封面图 — overflow-hidden 将图片缩放限制在容器内 */}
      <Link
        to={`/post/${post.id}`}
        className="block overflow-hidden rounded-xl bg-slate-100"
        tabIndex={-1}
      >
        {coverImage ? (
          <img
            src={coverImage}
            alt={post.title}
            className="aspect-[4/3] w-full object-cover transition-transform duration-500 ease-out group-hover:scale-[1.06]"
          />
        ) : (
          <div className="aspect-[4/3] w-full bg-gradient-to-br from-slate-100 to-slate-200 flex items-center justify-center transition-transform duration-500 ease-out group-hover:scale-[1.04]">
            <span className="text-4xl opacity-20">📝</span>
          </div>
        )}
      </Link>

      <div className="flex flex-col flex-1 px-1">
        <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-accent mb-2">
          <span>{post.categoryName || '未分类'}</span>
          {post.readTime && (
            <>
              <span className="text-ink-light/40">·</span>
              <span className="text-ink-light normal-case tracking-normal font-normal">{post.readTime} 分钟阅读</span>
            </>
          )}
        </div>
        <Link to={`/post/${post.id}`}>
          <h3 className="font-serif text-xl font-bold text-ink leading-snug mb-2 group-hover:text-accent transition-colors duration-200">
            {post.title}
          </h3>
        </Link>
        {(post.summary || post.content) && (
          <p className="text-ink-light line-clamp-2 text-sm mb-4 flex-1">
            {post.summary || (post.content ? post.content.replace(/<[^>]+>/g, '').slice(0, 100) + '...' : '')}
          </p>
        )}
        <div className="mt-auto flex items-center gap-3">
          {!hideAuthor && (
            <>
              <Link to={`/profile/${post.authorId}`} className="hover:opacity-80 transition-opacity flex-shrink-0">
                {post.authorAvatar
                  ? <img src={post.authorAvatar} alt={post.authorName} className="h-8 w-8 rounded-full object-cover ring-2 ring-white" />
                  : <AvatarPlaceholder name={post.authorName} size={32} />
                }
              </Link>
              <div>
                <Link to={`/profile/${post.authorId}`} className="text-xs font-semibold text-ink hover:text-accent transition-colors">{post.authorName || '匿名'}</Link>
                <p className="text-[10px] text-ink-light">{formattedDate}</p>
              </div>
            </>
          )}
          {hideAuthor && (
            <p className="text-xs text-ink-light">{formattedDate}</p>
          )}
          {post.stat && (
            <div className="ml-auto flex items-center gap-2 text-xs text-ink-light">
              <span>👁 {post.stat.viewCount}</span>
            </div>
          )}
        </div>
      </div>
    </motion.article>
  );
}
