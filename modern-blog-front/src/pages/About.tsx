import { motion } from 'motion/react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export function About() {
  const navigate = useNavigate();
  return (
    <div className="mx-auto max-w-3xl px-4 sm:px-6 lg:px-8 py-20">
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
        className="text-center"
      >
        <h1 className="font-serif text-5xl font-bold text-ink mb-8">关于 Nova</h1>
        <p className="text-lg text-ink-light leading-relaxed mb-6 text-left md:text-center">
          Nova 是一个致力于探索设计、科技与极简生活艺术的现代博客平台。我们相信，在信息过载的时代，清晰、深刻且富有美感的内容比以往任何时候都更加重要。
        </p>
        <p className="text-lg text-ink-light leading-relaxed mb-12 text-left md:text-center">
          在这里，我们汇聚了来自世界各地的创作者、思想家和设计师，共同分享那些能够启发灵感、引发思考的故事。无论你是寻找设计灵感，还是探索前沿科技，亦或是追求更纯粹的生活方式，Nova 都将是你旅途中的一盏明灯。
        </p>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-8 mt-16 pt-16 border-t border-black/5 text-left md:text-center">
          <div>
            <h3 className="font-serif text-2xl font-bold text-ink mb-2">设计</h3>
            <p className="text-sm text-ink-light">发现美学与功能的完美平衡。</p>
          </div>
          <div>
            <h3 className="font-serif text-2xl font-bold text-ink mb-2">科技</h3>
            <p className="text-sm text-ink-light">探索重塑未来的创新技术。</p>
          </div>
          <div>
            <h3 className="font-serif text-2xl font-bold text-ink mb-2">生活</h3>
            <p className="text-sm text-ink-light">拥抱极简，专注于真正重要的事物。</p>
          </div>
        </div>
      </motion.div>
    </div>
  );
}
