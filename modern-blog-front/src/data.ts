export interface Author {
  name: string;
  avatar: string;
  role: string;
}

export interface BlogPost {
  id: string;
  title: string;
  excerpt: string;
  content: string;
  coverImage: string;
  date: string;
  readTime: string;
  category: string;
  tags: string[];
  author: Author;
}

export const BLOG_POSTS: BlogPost[] = [
  {
    id: '1',
    title: '极简主义：在喧嚣世界中寻找平静',
    excerpt: '探索如何通过减少物质和数字杂物，为生活腾出更多空间，专注于真正重要的事情。',
    content: `
      <p>在当今快节奏、信息过载的世界里，极简主义不仅仅是一种审美选择，更是一种生存策略。它关乎于有意地减少生活中的非必需品，从而为真正重要的人和事腾出空间。</p>
      <h2>数字极简</h2>
      <p>我们每天被无数的通知、邮件和社交媒体动态轰炸。尝试每周进行一次"数字排毒"，关闭非必要的推送，设定固定的时间检查手机。你会惊讶地发现，自己突然多出了那么多时间。</p>
      <h2>物质做减法</h2>
      <p>审视你的周围，有多少物品是你过去一年里从未碰过的？将它们捐赠或回收。一个整洁的环境能带来清晰的思维。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1494438639946-1ebd1d20bf85?auto=format&fit=crop&q=80&w=1600',
    date: '2024-03-15',
    readTime: '5 分钟阅读',
    category: '生活方式',
    tags: ['极简主义', '生活哲学', '效率'],
    author: {
      name: 'Elena Rodriguez',
      avatar: 'https://images.unsplash.com/photo-1438761681033-6461ffad8d80?auto=format&fit=crop&q=80&w=150',
      role: '生活方式编辑'
    }
  },
  {
    id: '2',
    title: 'AI 时代的界面设计范式转移',
    excerpt: '随着生成式 AI 的普及，传统的图形用户界面（GUI）正在向自然语言用户界面（LUI）演变。',
    content: `
      <p>从命令行到图形界面，再到如今的自然语言对话框，人机交互的方式正在经历一场深刻的变革。AI 的加入让机器开始"理解"人类的意图，而不仅仅是执行指令。</p>
      <h2>隐形 UI 的崛起</h2>
      <p>最好的界面是没有界面。未来的应用可能不需要复杂的菜单和按钮，用户只需表达需求，系统便会自动组合功能并提供结果。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?auto=format&fit=crop&q=80&w=1600',
    date: '2024-03-12',
    readTime: '8 分钟阅读',
    category: '设计',
    tags: ['AI', 'UI/UX', '未来趋势'],
    author: {
      name: 'David Kim',
      avatar: 'https://images.unsplash.com/photo-1472099645785-5658abf4ff4e?auto=format&fit=crop&q=80&w=150',
      role: '产品设计师'
    }
  },
  {
    id: '3',
    title: '空间计算：Apple Vision Pro 带来的启示',
    excerpt: '超越二维屏幕，探索三维数字空间中的无限可能与设计挑战。',
    content: `
      <p>Apple Vision Pro 的发布标志着空间计算时代的正式开启。数字内容不再被局限于矩形屏幕内，而是与现实世界无缝融合。</p>
      <h2>深度与层级</h2>
      <p>在空间计算中，Z 轴变得与 X 轴和 Y 轴同样重要。设计师需要考虑元素的深度、阴影以及它们在物理空间中的相对位置。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1592478411213-6153e4ebc07d?auto=format&fit=crop&q=80&w=1600',
    date: '2024-03-10',
    readTime: '10 分钟阅读',
    category: '科技',
    tags: ['空间计算', 'AR/VR', '苹果'],
    author: {
      name: 'James Wilson',
      avatar: 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?auto=format&fit=crop&q=80&w=150',
      role: '技术研究员'
    }
  },
  {
    id: '4',
    title: '京都的侘寂美学之旅',
    excerpt: '在古老的寺庙和隐秘的庭院中，体验接受不完美与无常的日本传统美学。',
    content: `
      <p>侘寂（Wabi-sabi）是一种欣赏不完美、无常和未完成之美的世界观。在京都的枯山水庭院和古老的茶室中，这种美学得到了淋漓尽致的体现。</p>
      <h2>苔藓与青石</h2>
      <p>西芳寺的苔藓，龙安寺的枯山水，它们不追求对称和华丽，而是展现自然随时间留下的痕迹。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1493976040374-85c8e12f0c0e?auto=format&fit=crop&q=80&w=1600',
    date: '2024-03-05',
    readTime: '7 分钟阅读',
    category: '旅行',
    tags: ['日本', '美学', '旅行指南'],
    author: {
      name: 'Anna Lee',
      avatar: 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&q=80&w=150',
      role: '自由撰稿人'
    }
  },
  {
    id: '5',
    title: '排版艺术：让文字呼吸',
    excerpt: '字距、行高与留白：探讨如何通过微小的排版调整，大幅提升阅读体验。',
    content: `
      <p>优秀的排版是隐形的。当读者完全沉浸在内容中，而没有注意到字体的存在时，排版就成功了。</p>
      <h2>留白的力量</h2>
      <p>不要害怕空白。适当的页边距和段落间距能让文字"呼吸"，减轻读者的视觉疲劳。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1515378791036-0648a3ef77b2?auto=format&fit=crop&q=80&w=1600',
    date: '2024-02-28',
    readTime: '6 分钟阅读',
    category: '设计',
    tags: ['排版', '字体', '设计基础'],
    author: {
      name: 'David Kim',
      avatar: 'https://images.unsplash.com/photo-1472099645785-5658abf4ff4e?auto=format&fit=crop&q=80&w=150',
      role: '产品设计师'
    }
  },
  {
    id: '6',
    title: '深层工作：如何在分心的世界中保持专注',
    excerpt: '掌握深度工作的技巧，在碎片化时代重新获得创造力和生产力。',
    content: `
      <p>深层工作是指在无干扰的状态下进行专注的职业活动，使个人的认知能力达到极限。</p>
      <h2>时间块管理</h2>
      <p>将一天划分为不同的时间块，每个时间块只专注于一项特定任务，拒绝多任务处理的诱惑。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&q=80&w=1600',
    date: '2024-02-20',
    readTime: '12 分钟阅读',
    category: '生活方式',
    tags: ['效率', '专注', '心理学'],
    author: {
      name: 'Marcus Chen',
      avatar: 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?auto=format&fit=crop&q=80&w=150',
      role: '首席设计师'
    }
  },
  {
    id: '7',
    title: '数字游民的生存指南',
    excerpt: '如何在世界各地保持高效工作，同时享受旅行的乐趣？这是一份写给现代游民的实用指南。',
    content: `
      <p>随着远程工作的普及，越来越多的人选择成为数字游民。他们带着笔记本电脑，在巴厘岛的海滩、清迈的咖啡馆或里斯本的共享办公空间里工作。</p>
      <h2>建立规律</h2>
      <p>自由的最大敌人是缺乏自律。即使你身处度假胜地，也需要建立一套适合自己的工作规律。固定工作时间，划分工作区和休息区，是保持高效的关键。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1522202176988-66273c2fd55f?auto=format&fit=crop&q=80&w=1600',
    date: '2024-03-01',
    readTime: '9 分钟阅读',
    category: '旅行',
    tags: ['数字游民', '远程工作', '生活方式'],
    author: {
      name: 'Alex Rivera',
      avatar: 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?auto=format&fit=crop&q=80&w=150',
      role: '自由撰稿人'
    }
  },
  {
    id: '8',
    title: '咖啡冲煮的科学与艺术',
    excerpt: '从水温到研磨度，探索一杯完美手冲咖啡背后的科学原理。',
    content: `
      <p>冲煮咖啡不仅仅是把热水倒在咖啡粉上。它是一个涉及化学萃取、热力学和流体力学的复杂过程。</p>
      <h2>萃取的平衡</h2>
      <p>完美的萃取需要找到酸度、甜度和苦味之间的平衡。水温过高或研磨过细会导致过度萃取，产生苦涩味；反之则会导致萃取不足，口感偏酸。</p>
    `,
    coverImage: 'https://images.unsplash.com/photo-1497935586351-b67a49e012bf?auto=format&fit=crop&q=80&w=1600',
    date: '2024-03-05',
    readTime: '6 分钟阅读',
    category: '生活方式',
    tags: ['咖啡', '美食', '科学'],
    author: {
      name: 'Sarah Jenkins',
      avatar: 'https://images.unsplash.com/photo-1438761681033-6461ffad8d80?auto=format&fit=crop&q=80&w=150',
      role: '建筑评论家'
    }
  }
];
