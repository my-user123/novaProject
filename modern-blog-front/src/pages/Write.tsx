import { useEffect, useMemo, useRef, useState } from 'react';
/*  */import { ArrowLeft, ArrowRight, AlertTriangle, BookOpen, Globe, Image, Lock, Sparkles, X, CheckCircle2 } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { useNavigate } from 'react-router-dom';
import { articleApi } from '../api/article';
import { categoryApi } from '../api/category';
import { workspaceApi } from '../api/workspace';
import { fileUploadApi } from '../api/fileUpload';
import { Category } from '../types';
import { useAuth } from '../context/AuthContext';
import request from '../api/request';

interface Workspace {
  id: number;
  name: string;
  isPublic: number;
}

type WorkspaceFormState = {
  name: string;
  description: string;
  coverUrl: string;
  isPublic: 0 | 1;
};

type PublishIntent = 'publish' | 'draft' | null;
type CompletionState = {
  type: 'publish' | 'draft';
  title: string;
  subtitle: string;
};

const MAX_TITLE = 20;
const MAX_SUMMARY = 20;
const MAX_TAGS = 5;
const STEP_COUNT = 7;
const WRITE_DRAFT_STORAGE_KEY = 'write_draft_v1';

type WriteDraftPayload = {
  content: string;
  title: string;
  summary: string;
  coverUrl: string;
  categoryId: number | '';
  tags: string[];
  readTime: number | null;
  workspaceId: number | null;
  isPublic: 0 | 1;
};

export function Write() {
  const navigate = useNavigate();
  const { user } = useAuth();

  const [content, setContent] = useState('');
  const [title, setTitle] = useState('');
  const [summary, setSummary] = useState('');
  const [coverUrl, setCoverUrl] = useState('');
  const [categoryId, setCategoryId] = useState<number | ''>('');
  const [tags, setTags] = useState<string[]>([]);
  const [tagInput, setTagInput] = useState('');
  const [readTime, setReadTime] = useState<number | null>(null);

  const [workspaceId, setWorkspaceId] = useState<number | null>(null);
  const [isPublic, setIsPublic] = useState<0 | 1>(1);
  const [visibilityWarning, setVisibilityWarning] = useState('');
  const visibilityTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const [categories, setCategories] = useState<Category[]>([]);
  const [workspaces, setWorkspaces] = useState<Workspace[]>([]);
  const [hasFetchedCategories, setHasFetchedCategories] = useState(false);
  const [hasFetchedWorkspaces, setHasFetchedWorkspaces] = useState(false);
  const [isLoadingWorkspaces, setIsLoadingWorkspaces] = useState(false);

  const [wizardOpen, setWizardOpen] = useState(false);
  const [showUnsavedModal, setShowUnsavedModal] = useState(false);
  const [activeStep, setActiveStep] = useState(0);
  const [publishIntent, setPublishIntent] = useState<PublishIntent>(null);
  const stepRailRef = useRef<HTMLDivElement | null>(null);
  const stepSectionRefs = useRef<Array<HTMLElement | null>>([]);
  const programmaticScrollRef = useRef(false);

  const [isGeneratingCover, setIsGeneratingCover] = useState(false);
  const [isUploadingCover, setIsUploadingCover] = useState(false);
  const [aiPrompt, setAiPrompt] = useState('');
  const [aiCoverCandidates, setAiCoverCandidates] = useState<string[]>([]);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [showWorkspaceModal, setShowWorkspaceModal] = useState(false);
  const [workspaceForm, setWorkspaceForm] = useState<WorkspaceFormState>({
    name: '',
    description: '',
    coverUrl: '',
    isPublic: 1,
  });
  const [workspaceFormError, setWorkspaceFormError] = useState('');
  const [workspaceCreateLoading, setWorkspaceCreateLoading] = useState(false);
  const [workspaceAiPrompt, setWorkspaceAiPrompt] = useState('');
  const [workspaceAiCoverCandidates, setWorkspaceAiCoverCandidates] = useState<string[]>([]);
  const [isGeneratingWorkspaceCover, setIsGeneratingWorkspaceCover] = useState(false);
  const [isUploadingWorkspaceCover, setIsUploadingWorkspaceCover] = useState(false);
  const workspaceFileInputRef = useRef<HTMLInputElement | null>(null);

  const [loading, setLoading] = useState(false);
  const [draftLoading, setDraftLoading] = useState(false);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');
  const [completion, setCompletion] = useState<CompletionState | null>(null);
  const draftHydratedRef = useRef(false);
  const latestDraftRef = useRef<WriteDraftPayload | null>(null);

  const buildDraftPayload = (overrides: Partial<WriteDraftPayload> = {}): WriteDraftPayload => ({
    content,
    title,
    summary,
    coverUrl,
    categoryId,
    tags,
    readTime,
    workspaceId,
    isPublic,
    ...overrides,
  });

  const persistDraftNow = (overrides: Partial<WriteDraftPayload> = {}) => {
    const payload = buildDraftPayload(overrides);
    latestDraftRef.current = payload;
    localStorage.setItem(WRITE_DRAFT_STORAGE_KEY, JSON.stringify(payload));
  };

  const clearLocalDraft = () => {
    localStorage.removeItem(WRITE_DRAFT_STORAGE_KEY);
  };

  useEffect(() => {
    if (!user) {
      navigate('/login');
    }
  }, [user, navigate]);

  useEffect(() => {
    try {
      const raw = localStorage.getItem(WRITE_DRAFT_STORAGE_KEY);
      if (!raw) {
        draftHydratedRef.current = true;
        return;
      }
      const parsed = JSON.parse(raw) as Partial<WriteDraftPayload>;
      if (typeof parsed.content === 'string') setContent(parsed.content);
      if (typeof parsed.title === 'string') setTitle(parsed.title);
      if (typeof parsed.summary === 'string') setSummary(parsed.summary);
      if (typeof parsed.coverUrl === 'string') setCoverUrl(parsed.coverUrl);
      if (typeof parsed.categoryId === 'number' || parsed.categoryId === '') setCategoryId(parsed.categoryId);
      if (Array.isArray(parsed.tags)) setTags(parsed.tags.filter((item): item is string => typeof item === 'string'));
      if (typeof parsed.readTime === 'number' || parsed.readTime === null) setReadTime(parsed.readTime);
      if (typeof parsed.workspaceId === 'number' || parsed.workspaceId === null) setWorkspaceId(parsed.workspaceId);
      if (parsed.isPublic === 0 || parsed.isPublic === 1) setIsPublic(parsed.isPublic);
    } catch {
      localStorage.removeItem(WRITE_DRAFT_STORAGE_KEY);
    } finally {
      draftHydratedRef.current = true;
    }
  }, []);

  useEffect(() => {
    if (!draftHydratedRef.current) return;
    persistDraftNow();
  }, [content, title, summary, coverUrl, categoryId, tags, readTime, workspaceId, isPublic]);

  // 兜底：路由切换卸载时再落一次盘，避免快速点击跳转导致最后几个字丢失。
  useEffect(() => {
    return () => {
      if (!draftHydratedRef.current) return;
      const payload = latestDraftRef.current;
      if (!payload) return;
      localStorage.setItem(WRITE_DRAFT_STORAGE_KEY, JSON.stringify(payload));
    };
  }, []);

  useEffect(() => {
    if (!wizardOpen || activeStep !== 1 || hasFetchedCategories) return;
    const fetchCategories = async () => {
      try {
        const res = await categoryApi.list();
        setCategories(res.data || []);
        setHasFetchedCategories(true);
      } catch (e: any) {
        setError(e.message || '加载分类失败');
      }
    };
    fetchCategories();
  }, [wizardOpen, activeStep, hasFetchedCategories]);

  useEffect(() => {
    if (!wizardOpen || activeStep !== 6 || publishIntent !== 'publish' || hasFetchedWorkspaces) return;
    const fetchWorkspaces = async () => {
      setIsLoadingWorkspaces(true);
      try {
        const res = await workspaceApi.myList();
        const list = res.data || [];
        setWorkspaces(list);
        setWorkspaceId(list.length > 0 ? list[0].id : null);
        setHasFetchedWorkspaces(true);
      } catch (e: any) {
        setError(e.message || '加载专栏失败');
      } finally {
        setIsLoadingWorkspaces(false);
      }
    };
    fetchWorkspaces();
  }, [wizardOpen, activeStep, publishIntent, hasFetchedWorkspaces]);

  useEffect(() => {
    if (publishIntent !== 'publish' || workspaceId === null) {
      setVisibilityWarning('');
      return;
    }
    if (visibilityTimerRef.current) clearTimeout(visibilityTimerRef.current);
    visibilityTimerRef.current = setTimeout(async () => {
      try {
        const res = await request.post<any, any>('/article/check-visibility', {
          workSpaceId: workspaceId,
          articleVisibility: isPublic,
        });
        const finalVisibility: number = res.data;
        if (finalVisibility !== isPublic) {
          setIsPublic(finalVisibility as 0 | 1);
          setVisibilityWarning('所选专栏是私密专栏，文章可见性已自动调整为私密');
        } else {
          setVisibilityWarning('');
        }
      } catch {
        // ignore visibility check failure
      }
    }, 200);

    return () => {
      if (visibilityTimerRef.current) clearTimeout(visibilityTimerRef.current);
    };
  }, [workspaceId, isPublic, publishIntent]);

  const contentPreview = useMemo(() => {
    const text = content.trim();
    if (!text) return '正文预览会在这里呈现';
    if (text.length <= 38) return text;
    return `${text.slice(0, 20)}...${text.slice(-12)}`;
  }, [content]);

  const hasUnsavedContent =
    content.trim().length > 0 ||
    title.trim().length > 0 ||
    summary.trim().length > 0 ||
    tags.length > 0;

  useEffect(() => {
    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      if (!hasUnsavedContent) return;
      event.preventDefault();
      event.returnValue = '';
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [hasUnsavedContent]);

  const resetWizardState = () => {
    setActiveStep(0);
    setPublishIntent(null);
    setWorkspaceId(null);
    setIsPublic(1);
    setVisibilityWarning('');
    setError('');
  };

  const resetWorkspaceForm = () => {
    setWorkspaceForm({
      name: '',
      description: '',
      coverUrl: '',
      isPublic: 1,
    });
    setWorkspaceAiPrompt('');
    setWorkspaceAiCoverCandidates([]);
    setWorkspaceFormError('');
  };

  const openWizard = () => {
    if (!content.trim()) {
      setError('请先输入正文内容');
      return;
    }
    resetWizardState();
    setWizardOpen(true);
  };

  const closeWizard = () => {
    setWizardOpen(false);
    setError('');
    setCompletion(null);
    setShowWorkspaceModal(false);
  };

  const handleBack = () => {
    if (hasUnsavedContent) {
      setShowUnsavedModal(true);
      return;
    }
    navigate(-1);
  };

  const addTagsFromInput = () => {
    const parts = tagInput.split(/[,，]/).map(t => t.trim()).filter(Boolean);
    if (parts.length === 0) return;

    const next = [...tags];
    for (const item of parts) {
      if (next.length >= MAX_TAGS) break;
      if (!next.includes(item)) next.push(item);
    }
    setTags(next);
    setTagInput('');
  };

  const handleTagInputKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter' || e.key === ',') {
      e.preventDefault();
      if (tagInput.trim()) {
        addTagsFromInput();
      } else if (e.key === 'Enter') {
        goNext();
      }
    }
  };

  const removeTag = (tagToRemove: string) => {
    setTags(tags.filter(t => t !== tagToRemove));
  };

  const handleLocalCoverUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    // 允许连续上传同一文件时重复触发 onChange。
    e.target.value = '';
    setError('');
    setIsUploadingCover(true);
    try {
      // 文章封面走统一上传接口，后端会转存到 COS 并返回可访问 URL。
      const res = await fileUploadApi.uploadArticleCover(file);
      setCoverUrl(res.data.url);
    } catch (err: any) {
      setError(err?.message || '上传文章封面失败');
    } finally {
      setIsUploadingCover(false);
    }
  };

  const handleGenerateAICover = () => {
    setIsGeneratingCover(true);
    const seed = aiPrompt.trim() || 'article-cover';
    setTimeout(() => {
      const base = Date.now();
      const candidates = [0, 1, 2, 3].map(index => {
        const idSeed = `${seed}-${base + index}`;
        return `https://picsum.photos/seed/${encodeURIComponent(idSeed)}/960/720`;
      });
      setAiCoverCandidates(candidates);
      setIsGeneratingCover(false);
      if (!coverUrl && candidates[0]) setCoverUrl(candidates[0]);
    }, 1200);
  };

  const handleWorkspaceLocalCoverUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    // 允许连续上传同一文件时重复触发 onChange。
    e.target.value = '';
    setWorkspaceFormError('');
    setIsUploadingWorkspaceCover(true);
    try {
      // 专栏封面走统一上传接口，后端会转存到 COS 并返回可访问 URL。
      const res = await fileUploadApi.uploadWorkspaceCover(file);
      setWorkspaceForm(prev => ({ ...prev, coverUrl: res.data.url }));
    } catch (err: any) {
      setWorkspaceFormError(err?.message || '上传专栏封面失败');
    } finally {
      setIsUploadingWorkspaceCover(false);
    }
  };

  const handleGenerateWorkspaceAICover = () => {
    setIsGeneratingWorkspaceCover(true);
    const seed = workspaceAiPrompt.trim() || 'workspace-cover';
    setTimeout(() => {
      const base = Date.now();
      const candidates = [0, 1, 2, 3].map(index => {
        const idSeed = `${seed}-${base + index}`;
        return `https://picsum.photos/seed/${encodeURIComponent(idSeed)}/960/720`;
      });
      setWorkspaceAiCoverCandidates(candidates);
      setIsGeneratingWorkspaceCover(false);
      setWorkspaceForm(prev => ({
        ...prev,
        coverUrl: prev.coverUrl || candidates[0] || '',
      }));
    }, 1200);
  };

  const handleCreateWorkspace = async () => {
    const name = workspaceForm.name.trim();
    const description = workspaceForm.description.trim();
    if (!name) {
      setWorkspaceFormError('请输入专栏名称');
      return;
    }
    if (!description) {
      setWorkspaceFormError('请输入专栏描述');
      return;
    }

    setWorkspaceFormError('');
    setWorkspaceCreateLoading(true);
    try {
      const res = await workspaceApi.create({
        name,
        description,
        coverUrl: workspaceForm.coverUrl || undefined,
        isPublic: workspaceForm.isPublic,
      });
      const created = res.data;
      if (created) {
        setWorkspaces(prev => [created, ...prev]);
        setWorkspaceId(created.id);
      }
      setHasFetchedWorkspaces(true);
      setShowWorkspaceModal(false);
      resetWorkspaceForm();
    } catch (e: any) {
      setWorkspaceFormError(e.message || '创建专栏失败');
    } finally {
      setWorkspaceCreateLoading(false);
    }
  };

  const validateCurrentStep = (step: number) => {
    if (step === 0) {
      if (!title.trim()) return '请先提炼标题';
      if (title.trim().length > MAX_TITLE) return `标题不能超过${MAX_TITLE}字`;
    }
    if (step === 1 && !categoryId) {
      return '请选择一个分类';
    }
    if (step === 4 && summary.trim().length > MAX_SUMMARY) {
      return `摘要不能超过${MAX_SUMMARY}字`;
    }
    if (step === 6 && !publishIntent) {
      return '请选择发布或存草稿';
    }
    return '';
  };

  const goNext = () => {
    setError('');
    const validation = validateCurrentStep(activeStep);
    if (validation) {
      setError(validation);
      return;
    }
    setActiveStep(prev => Math.min(prev + 1, STEP_COUNT - 1));
  };

  const goPrev = () => {
    setError('');
    setActiveStep(prev => Math.max(prev - 1, 0));
  };

  const scrollToStep = (index: number, behavior: ScrollBehavior = 'smooth') => {
    const section = stepSectionRefs.current[index];
    if (!section) return;
    programmaticScrollRef.current = true;
    section.scrollIntoView({ behavior, block: 'start' });
    window.setTimeout(() => {
      programmaticScrollRef.current = false;
    }, behavior === 'smooth' ? 380 : 0);
  };

  const handleStepRailScroll = () => {
    if (programmaticScrollRef.current || !stepRailRef.current) return;
    const railTop = stepRailRef.current.getBoundingClientRect().top;
    let nearestStep = activeStep;
    let nearestDistance = Number.POSITIVE_INFINITY;

    stepSectionRefs.current.forEach((section, index) => {
      if (!section) return;
      const distance = Math.abs(section.getBoundingClientRect().top - railTop);
      if (distance < nearestDistance) {
        nearestDistance = distance;
        nearestStep = index;
      }
    });

    if (nearestStep !== activeStep) {
      setActiveStep(nearestStep);
      setError('');
    }
  };

  useEffect(() => {
    if (!wizardOpen) return;
    scrollToStep(activeStep, 'smooth');
  }, [activeStep, wizardOpen]);

  const quickSaveDraft = async (andLeave = false) => {
    setError('');
    setDraftLoading(true);
    try {
      await articleApi.saveDraft({
        title: title.trim() || undefined,
        summary: summary.trim() || undefined,
        content: content.trim() || undefined,
        coverUrl: coverUrl || undefined,
        categoryId: categoryId || undefined,
        readTime: readTime ?? undefined,
      });
      setSuccessMsg('草稿已保存');
      setTimeout(() => setSuccessMsg(''), 2500);
      if (andLeave) navigate('/');
    } catch (e: any) {
      setError(e.message || '保存草稿失败');
    } finally {
      setDraftLoading(false);
    }
  };

  const confirmPublish = async () => {
    setError('');
    if (!content.trim()) {
      setError('正文不能为空');
      return;
    }
    if (!title.trim()) {
      setError('标题不能为空');
      return;
    }
    if (!categoryId) {
      setError('请选择分类');
      return;
    }

    setLoading(true);
    try {
      const res = await articleApi.create({
        title: title.trim(),
        summary: summary.trim() || undefined,
        content,
        coverUrl: coverUrl || undefined,
        categoryId,
        tags,
        workspaceId: workspaceId ?? undefined,
        publicOfArticle: isPublic,
        readTime: readTime ?? undefined,
      });
      setCompletion({
        type: 'publish',
        title: '发布成功',
        subtitle: '世界可以看到你的文章了',
      });
      clearLocalDraft();
      setTimeout(() => {
        closeWizard();
        navigate(`/post/${res.data || ''}`);
      }, 1400);
    } catch (e: any) {
      setError(e.message || '发布失败，请稍后重试');
    } finally {
      setLoading(false);
    }
  };

  const confirmDraft = async () => {
    setError('');
    setDraftLoading(true);
    try {
      await articleApi.saveDraft({
        title: title.trim() || undefined,
        summary: summary.trim() || undefined,
        content: content || undefined,
        coverUrl: coverUrl || undefined,
        categoryId: categoryId || undefined,
        readTime: readTime ?? undefined,
      });
      setCompletion({
        type: 'draft',
        title: '草稿已保存',
        subtitle: '已放入你的草稿箱，随时可以继续写',
      });
      setTimeout(() => {
        setSuccessMsg('草稿已保存到草稿箱');
        setTimeout(() => setSuccessMsg(''), 2200);
        closeWizard();
      }, 1200);
    } catch (e: any) {
      setError(e.message || '保存失败，请稍后重试');
    } finally {
      setDraftLoading(false);
    }
  };

  const handleSubmitFinal = async () => {
    const validation = validateCurrentStep(6);
    if (validation) {
      setError(validation);
      return;
    }
    if (publishIntent === 'publish') {
      await confirmPublish();
      return;
    }
    await confirmDraft();
  };

  const handleEnterToNext = (e: React.KeyboardEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      goNext();
    }
  };

  const handleCategoryStepEnter = (e: React.KeyboardEvent<HTMLDivElement>) => {
    if (e.key !== 'Enter' || e.shiftKey) return;
    e.preventDefault();
    if (!categoryId) {
      setError('请选择一个分类');
      return;
    }
    goNext();
  };

  return (
    <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="min-h-screen bg-paper">
      <div className="sticky top-0 z-40 border-b border-black/5 bg-paper/90 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
          <div className="flex min-w-0 items-center gap-3">
            <button
              onClick={handleBack}
              className="-ml-2 rounded-full p-2 text-ink-light transition-colors hover:bg-black/5 hover:text-ink"
              aria-label="返回"
            >
              <ArrowLeft className="h-5 w-5" />
            </button>
            <span className="truncate font-serif text-xl font-bold text-ink">分享您的想法</span>
          </div>

          <button
            onClick={openWizard}
            disabled={loading || draftLoading}
            className="rounded-full bg-ink px-6 py-2 text-sm font-semibold text-white shadow-md transition-all hover:scale-105 hover:bg-ink/90 active:scale-95 disabled:opacity-60"
          >
            发布
          </button>
        </div>
      </div>

      <div className="mx-auto flex max-w-6xl flex-col px-4 sm:px-6 lg:px-8">
        <AnimatePresence>
          {(error || successMsg) && (
            <motion.div
              initial={{ opacity: 0, y: -8 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -8 }}
              className={`mt-6 rounded-xl border px-4 py-3 text-sm ${
                error
                  ? 'border-red-100 bg-red-50 text-red-600'
                  : 'border-emerald-100 bg-emerald-50 text-emerald-700'
              }`}
            >
              {error || `✓ ${successMsg}`}
            </motion.div>
          )}
        </AnimatePresence>

        <textarea
          value={content}
          onChange={e => {
            const nextContent = e.target.value;
            setContent(nextContent);
            // 输入瞬间同步一份，防止快速跳转导致 effect 尚未执行就卸载。
            if (draftHydratedRef.current) {
              persistDraftNow({ content: nextContent });
            }
          }}
          placeholder="从这里开始，进入心流。"
          className="min-h-[calc(100vh-9rem)] w-full resize-none border-none bg-transparent py-10 text-lg leading-[1.95] text-ink/90 placeholder:text-ink/25 focus:outline-none focus:ring-0"
        />
      </div>

      <AnimatePresence>
        {showUnsavedModal && (
          <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              className="absolute inset-0 bg-black/40 backdrop-blur-sm"
            />
            <motion.div
              initial={{ opacity: 0, scale: 0.95, y: 10 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.95, y: 10 }}
              className="relative w-full max-w-sm rounded-3xl bg-paper p-6 shadow-2xl"
            >
              <h3 className="mb-2 font-serif text-lg font-bold text-ink">离开此页面？</h3>
              <p className="mb-6 text-sm text-ink-light">正文尚未处理，是否先存草稿？</p>
              <div className="flex items-center justify-end gap-3">
                <button
                  onClick={() => setShowUnsavedModal(false)}
                  className="rounded-full px-4 py-2 text-sm font-medium text-ink-light transition-colors hover:text-ink"
                >
                  继续编辑
                </button>
                <button
                  onClick={() => {
                    setShowUnsavedModal(false);
                    navigate(-1);
                  }}
                  className="rounded-full px-4 py-2 text-sm font-medium text-red-500 transition-colors hover:text-red-600"
                >
                  直接离开
                </button>
                <button
                  onClick={async () => {
                    setShowUnsavedModal(false);
                    await quickSaveDraft(true);
                  }}
                  className="rounded-full bg-ink px-6 py-2 text-sm font-medium text-white transition-colors hover:bg-ink/90"
                >
                  存草稿并离开
                </button>
              </div>
            </motion.div>
          </div>
        )}
      </AnimatePresence>

      <AnimatePresence>
        {showWorkspaceModal && (
          <div className="fixed inset-0 z-[70] flex items-center justify-center p-4">
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              className="absolute inset-0 bg-black/45 backdrop-blur-sm"
              onClick={() => {
                setShowWorkspaceModal(false);
                setWorkspaceFormError('');
              }}
            />
            <motion.div
              initial={{ opacity: 0, y: 18, scale: 0.96 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: 18, scale: 0.96 }}
              className="relative z-10 w-full max-w-2xl rounded-[2rem] border border-black/10 bg-paper p-6 shadow-2xl sm:p-8"
            >
              <div className="mb-6 flex items-start justify-between gap-4">
                <div>
                  <h3 className="font-serif text-2xl font-bold text-ink">创建专栏</h3>
                  <p className="mt-1 text-sm text-ink-light">创建成功后会自动选中这个专栏，再继续发布即可。</p>
                </div>
                <button
                  onClick={() => {
                    setShowWorkspaceModal(false);
                    setWorkspaceFormError('');
                  }}
                  className="rounded-full bg-black/5 p-2 text-ink-light transition-colors hover:bg-black/10 hover:text-ink"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>

              {workspaceFormError && (
                <div className="mb-4 rounded-xl border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-600">
                  {workspaceFormError}
                </div>
              )}

              <div className="grid gap-6 lg:grid-cols-[1.1fr_0.9fr]">
                <div className="space-y-4">
                  <label className="block text-sm font-medium text-ink">
                    <span className="mb-2 block">专栏名称</span>
                    <input
                      value={workspaceForm.name}
                      onChange={e => setWorkspaceForm(prev => ({ ...prev, name: e.target.value }))}
                      placeholder="例如：雨夜札记"
                      className="w-full rounded-2xl border border-black/10 bg-white px-4 py-3 text-sm text-ink outline-none transition focus:border-ink/30"
                    />
                  </label>

                  <label className="block text-sm font-medium text-ink">
                    <span className="mb-2 block">专栏描述</span>
                    <textarea
                      value={workspaceForm.description}
                      onChange={e => setWorkspaceForm(prev => ({ ...prev, description: e.target.value }))}
                      placeholder="用一句话概括这个专栏会写什么"
                      className="h-28 w-full resize-none rounded-2xl border border-black/10 bg-white px-4 py-3 text-sm text-ink outline-none transition focus:border-ink/30"
                    />
                  </label>

                  <div>
                    <span className="mb-2 block text-sm font-medium text-ink">专栏可见性</span>
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        onClick={() => setWorkspaceForm(prev => ({ ...prev, isPublic: 1 }))}
                        className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-medium transition-colors ${
                          workspaceForm.isPublic === 1
                            ? 'border-ink bg-ink text-white'
                            : 'border-black/10 bg-white text-ink-light hover:border-ink/30'
                        }`}
                      >
                        <Globe className="h-4 w-4" />
                        公开
                      </button>
                      <button
                        onClick={() => setWorkspaceForm(prev => ({ ...prev, isPublic: 0 }))}
                        className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-medium transition-colors ${
                          workspaceForm.isPublic === 0
                            ? 'border-ink bg-ink text-white'
                            : 'border-black/10 bg-white text-ink-light hover:border-ink/30'
                        }`}
                      >
                        <Lock className="h-4 w-4" />
                        私密
                      </button>
                    </div>
                  </div>
                </div>

                <div className="space-y-4 rounded-[1.75rem] border border-black/8 bg-white/70 p-4">
                  <input
                    ref={workspaceFileInputRef}
                    type="file"
                    accept="image/*"
                    onChange={handleWorkspaceLocalCoverUpload}
                    className="hidden"
                  />

                  <div className="overflow-hidden rounded-[1.5rem] border border-black/8 bg-slate-100">
                    {workspaceForm.coverUrl ? (
                      <img src={workspaceForm.coverUrl} alt="workspace cover" className="aspect-[4/3] h-full w-full object-cover" />
                    ) : (
                      <div className="flex aspect-[4/3] items-center justify-center text-ink-light/35">
                        <BookOpen className="h-10 w-10" />
                      </div>
                    )}
                  </div>

                  <button
                    onClick={() => workspaceFileInputRef.current?.click()}
                    disabled={isUploadingWorkspaceCover}
                    className="flex w-full items-center justify-center gap-2 rounded-xl border border-black/10 bg-white px-4 py-3 text-sm font-semibold text-ink transition-colors hover:border-ink/30 disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    <Image className="h-4 w-4" />
                    {isUploadingWorkspaceCover ? '上传中...' : '本地上传封面'}
                  </button>

                  <div className="flex items-center gap-2 rounded-xl border border-black/10 bg-white px-3 py-2.5">
                    <input
                      value={workspaceAiPrompt}
                      onChange={e => setWorkspaceAiPrompt(e.target.value)}
                      placeholder="输入 AI 画面描述"
                      className="min-w-0 flex-1 border-none bg-transparent text-sm text-ink outline-none"
                    />
                    <button
                      onClick={handleGenerateWorkspaceAICover}
                      disabled={isGeneratingWorkspaceCover}
                      className="inline-flex items-center gap-1 rounded-lg bg-ink px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-ink/90 disabled:opacity-60"
                    >
                      {isGeneratingWorkspaceCover ? '生成中...' : <><Sparkles className="h-3.5 w-3.5" /> 生成</>}
                    </button>
                  </div>

                  {workspaceAiCoverCandidates.length > 0 && (
                    <div className="grid grid-cols-2 gap-2">
                      {workspaceAiCoverCandidates.map(url => (
                        <button
                          key={url}
                          onClick={() => setWorkspaceForm(prev => ({ ...prev, coverUrl: url }))}
                          className={`overflow-hidden rounded-xl border-2 transition ${
                            workspaceForm.coverUrl === url ? 'border-ink' : 'border-transparent hover:border-black/20'
                          }`}
                        >
                          <img src={url} alt="workspace ai cover" className="aspect-[4/3] h-full w-full object-cover" />
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              </div>

              <div className="mt-6 flex items-center justify-end gap-3">
                <button
                  onClick={() => {
                    setShowWorkspaceModal(false);
                    setWorkspaceFormError('');
                  }}
                  className="rounded-full px-4 py-2 text-sm font-medium text-ink-light transition-colors hover:text-ink"
                >
                  取消
                </button>
                <button
                  onClick={handleCreateWorkspace}
                  disabled={workspaceCreateLoading}
                  className="rounded-full bg-ink px-6 py-2 text-sm font-medium text-white transition-colors hover:bg-ink/90 disabled:opacity-60"
                >
                  {workspaceCreateLoading ? '创建中...' : '创建并选中'}
                </button>
              </div>
            </motion.div>
          </div>
        )}
      </AnimatePresence>

      <AnimatePresence>
        {wizardOpen && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/35 p-4 backdrop-blur-sm md:p-8"
          >
            <motion.div
              initial={{ opacity: 0, y: 20, scale: 0.98 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: 20, scale: 0.98 }}
              className="relative flex h-[90vh] w-full max-w-[1320px] flex-col overflow-hidden rounded-3xl border border-black/10 bg-[#f3f1ea] shadow-2xl"
            >
              <div className="flex h-16 items-center justify-between border-b border-black/5 bg-[#f3f1ea]/90 px-5 backdrop-blur-sm sm:px-8">
                <div className="flex items-center gap-3">
                  <span className="font-serif text-xl font-bold text-ink">发布设置</span>
                </div>
                <button
                  onClick={closeWizard}
                  className="rounded-full bg-black/5 p-2 text-ink-light transition-all duration-200 hover:bg-black/10 hover:text-ink hover:rotate-90"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>

              <div className="grid min-h-0 flex-1 grid-cols-1 md:grid-cols-2">
                <div className="relative flex items-center justify-center overflow-hidden border-b border-black/5 bg-[#ece8de] p-6 md:border-b-0 md:border-r md:p-10">
                  <motion.div
                    animate={{
                      y: [0, -10, 0],
                      scale: activeStep === 5 ? 1.02 : 1,
                    }}
                    transition={{ repeat: Infinity, duration: 5, ease: 'easeInOut' }}
                    className="relative z-10 flex w-full max-w-[360px] flex-col overflow-hidden rounded-3xl border border-black/5 bg-white shadow-2xl shadow-black/10"
                  >
                    <div className="h-44 w-full shrink-0 overflow-hidden bg-slate-100">
                      {coverUrl ? (
                        <img src={coverUrl} alt="cover" className="h-full w-full object-cover" />
                      ) : (
                        <div className="flex h-full items-center justify-center text-ink-light/40">
                          <Image className="h-10 w-10" />
                        </div>
                      )}
                    </div>

                      <div className="flex flex-1 flex-col space-y-2 p-6">
                      <div className="flex items-center gap-2">
                        {categoryId && (
                          <span className="rounded border border-accent/20 bg-accent/10 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-widest text-accent">
                            {categories.find(c => c.id === categoryId)?.name || '分类'}
                          </span>
                        )}
                        {publishIntent === 'draft' && (
                          <span className="rounded border border-amber-200 bg-amber-50 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-widest text-amber-700">
                            草稿
                          </span>
                        )}
                      </div>

                      <h3 className={`line-clamp-2 font-serif text-xl font-bold leading-snug ${title ? 'text-ink' : 'text-ink-light/50'}`}>{title || '请提炼一个标题'}</h3>

                      <p className="line-clamp-4 text-sm leading-relaxed text-ink-light">{contentPreview}</p>

                      {summary && (
                        <p className="line-clamp-2 border-l-2 border-black/10 pl-3 text-[13px] italic text-ink-light/90">{summary}</p>
                      )}

                      {readTime && (
                        <span className="inline-flex items-center gap-1.5 text-[11px] text-ink-light">
                          ☕ 约 {readTime} 分钟阅读
                        </span>
                      )}

                      <div className="mt-auto flex flex-wrap gap-1.5 pt-1">
                        {tags.slice(0, 4).map(tag => (
                          <span key={tag} className="rounded-full border border-black/10 bg-black/[0.03] px-2 py-0.5 text-[11px] text-ink-light">
                            #{tag}
                          </span>
                        ))}
                      </div>
                    </div>
                  </motion.div>

                  <span className="absolute bottom-5 text-[10px] tracking-[0.25em] text-ink-light/40">实时预览</span>
                </div>

                <div className="flex min-h-0 bg-paper">
                  <div className="hidden w-14 flex-col items-center justify-center gap-3 border-r border-black/5 md:flex">
                    {Array.from({ length: STEP_COUNT }).map((_, idx) => (
                      <button
                        key={idx}
                        onClick={() => setActiveStep(idx)}
                        aria-label={`跳转到步骤 ${idx + 1}`}
                        className={`h-2.5 w-2.5 rounded-full transition-all ${idx === activeStep ? 'scale-125 bg-accent' : 'bg-black/15 hover:bg-black/30'}`}
                      ></button>
                    ))}
                  </div>

                  <div className="flex min-h-0 flex-1 flex-col">

                  <div
                    ref={stepRailRef}
                    onScroll={handleStepRailScroll}
                    className="min-h-0 flex-1 overflow-y-auto px-6 py-6 scroll-smooth sm:px-8 snap-y snap-mandatory"
                  >
                    {error && (
                      <div className="mb-4 flex items-center gap-2 rounded-xl border border-red-100 bg-red-50 px-3 py-2 text-sm text-red-600">
                        <AlertTriangle className="h-4 w-4 shrink-0" />
                        {error}
                      </div>
                    )}

                    <section ref={el => { stepSectionRefs.current[0] = el; }} className="min-h-full snap-start py-2">
                      <div className={`space-y-5 rounded-2xl p-1 transition-opacity ${activeStep === 0 ? 'opacity-100' : 'opacity-40'}`}>
                        <h4 className="font-serif text-xl font-bold text-ink">1. 提炼标题</h4>
                        <p className="text-sm text-ink-light">给这段文字一个名字。</p>
                        <input
                          value={title}
                          onChange={e => setTitle(e.target.value)}
                          onKeyDown={handleEnterToNext}
                          maxLength={MAX_TITLE}
                          placeholder="例如：我在夜雨里重写了人生"
                          className="w-full rounded-2xl border border-black/10 bg-white px-4 py-3 text-base text-ink shadow-sm outline-none transition focus:border-ink/30"
                        />
                        <div className="text-right text-xs text-ink-light/60">{title.length}/{MAX_TITLE}</div>
                      </div>
                    </section>

                    <section ref={el => { stepSectionRefs.current[1] = el; }} className="min-h-full snap-start py-2">
                      <div className={`space-y-5 rounded-2xl p-1 transition-opacity ${activeStep === 1 ? 'opacity-100' : 'opacity-40'}`}>
                        <h4 className="font-serif text-xl font-bold text-ink">2. 选择分类</h4>
                        <p className="text-sm text-ink-light">选一个最贴近它的归属。</p>

                        {categories.length === 0 ? (
                          <div className="flex items-center gap-2 rounded-xl border border-black/10 bg-white px-4 py-3 text-sm text-ink-light">
                            <span className="inline-block h-3.5 w-3.5 animate-spin rounded-full border-2 border-ink/30 border-t-ink" />
                            加载分类中...
                          </div>
                        ) : (
                          <div
                            tabIndex={0}
                            onKeyDown={handleCategoryStepEnter}
                            className="flex flex-wrap gap-2 rounded-2xl focus:outline-none focus:ring-2 focus:ring-ink/15"
                          >
                            {categories.map(item => (
                              <button
                                key={item.id}
                                onClick={() => setCategoryId(item.id)}
                                className={`rounded-full border px-4 py-2 text-sm font-medium transition-colors ${
                                  categoryId === item.id
                                    ? 'border-ink bg-ink text-white'
                                    : 'border-black/10 bg-white text-ink hover:border-ink/30'
                                }`}
                              >
                                {item.name}
                              </button>
                            ))}
                          </div>
                        )}
                      </div>
                    </section>

                    <section ref={el => { stepSectionRefs.current[2] = el; }} className="min-h-full snap-start py-2">
                      <div className={`space-y-5 rounded-2xl p-1 transition-opacity ${activeStep === 2 ? 'opacity-100' : 'opacity-40'}`}>
                        <h4 className="font-serif text-xl font-bold text-ink">3. 输入标签</h4>
                        <p className="text-sm text-ink-light">回车或逗号添加，最多 5 个。留空也可继续。</p>

                        <div className="rounded-2xl border border-black/10 bg-white p-3">
                          <div className="mb-2 flex flex-wrap gap-2">
                            {tags.map(tag => (
                              <span key={tag} className="inline-flex items-center gap-1 rounded-full border border-black/10 bg-black/[0.03] px-2.5 py-1 text-xs text-ink">
                                #{tag}
                                <button onClick={() => removeTag(tag)} className="ml-0.5 text-ink-light/60 transition-colors hover:text-ink">×</button>
                              </span>
                            ))}
                          </div>
                          {tags.length < MAX_TAGS && (
                            <input
                              value={tagInput}
                              onChange={e => setTagInput(e.target.value.replace(/^[#＃]+/, ''))}
                              onKeyDown={handleTagInputKeyDown}
                              onBlur={addTagsFromInput}
                              placeholder="输入标签后按回车"
                              className="w-full border-none bg-transparent text-sm text-ink outline-none"
                            />
                          )}
                          <div className="mt-2 text-right text-xs text-ink-light/60">{tags.length}/{MAX_TAGS}</div>
                        </div>
                      </div>
                    </section>

                    <section ref={el => { stepSectionRefs.current[3] = el; }} className="min-h-full snap-start py-2">
                      <div className={`space-y-5 rounded-2xl p-1 transition-opacity ${activeStep === 3 ? 'opacity-100' : 'opacity-40'}`}>
                        <h4 className="font-serif text-xl font-bold text-ink">4. 视觉氛围</h4>
                        <p className="text-sm text-ink-light">上传封面，或生成 4 张候选图。</p>

                        <input
                          ref={fileInputRef}
                          type="file"
                          accept="image/*"
                          onChange={handleLocalCoverUpload}
                          className="hidden"
                        />

                        <div className="grid gap-3 sm:grid-cols-2">
                          <button
                            onClick={() => fileInputRef.current?.click()}
                            disabled={isUploadingCover}
                            className="flex items-center justify-center gap-2 rounded-xl border border-black/10 bg-white px-4 py-3 text-sm font-semibold text-ink transition-colors hover:border-ink/30 disabled:cursor-not-allowed disabled:opacity-60"
                          >
                            <Image className="h-4 w-4" />
                            {isUploadingCover ? '上传中...' : '本地上传封面'}
                          </button>

                          <div className="flex items-center gap-2 rounded-xl border border-black/10 bg-white px-3 py-2.5">
                            <input
                              value={aiPrompt}
                              onChange={e => setAiPrompt(e.target.value)}
                              onKeyDown={handleEnterToNext}
                              placeholder="输入 AI 画面描述"
                              className="min-w-0 flex-1 border-none bg-transparent text-sm text-ink outline-none"
                            />
                            <button
                              onClick={handleGenerateAICover}
                              disabled={isGeneratingCover}
                              className="inline-flex items-center gap-1 rounded-lg bg-ink px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-ink/90 disabled:opacity-60"
                            >
                              {isGeneratingCover ? '生成中...' : <><Sparkles className="h-3.5 w-3.5" /> 生成</>}
                            </button>
                          </div>
                        </div>

                        {aiCoverCandidates.length > 0 && (
                          <div className="grid grid-cols-2 gap-3">
                            {aiCoverCandidates.map(url => (
                              <button
                                key={url}
                                onClick={() => setCoverUrl(url)}
                                className={`overflow-hidden rounded-xl border-2 transition ${
                                  coverUrl === url ? 'border-ink' : 'border-transparent hover:border-black/20'
                                }`}
                              >
                                <img src={url} alt="ai cover" className="aspect-[4/3] h-full w-full object-cover" />
                              </button>
                            ))}
                          </div>
                        )}
                      </div>
                    </section>

                    <section ref={el => { stepSectionRefs.current[4] = el; }} className="min-h-full snap-start py-2">
                      <div className={`space-y-5 rounded-2xl p-1 transition-opacity ${activeStep === 4 ? 'opacity-100' : 'opacity-40'}`}>
                        <h4 className="font-serif text-xl font-bold text-ink">5. 简短摘要</h4>
                        <p className="text-sm text-ink-light">20 字以内，像一句片尾字幕。</p>
                        <textarea
                          value={summary}
                          onChange={e => setSummary(e.target.value)}
                          onKeyDown={handleEnterToNext}
                          maxLength={MAX_SUMMARY}
                          placeholder="例如：这是我和夜色和解的方式"
                          className="h-28 w-full resize-none rounded-2xl border border-black/10 bg-white px-4 py-3 text-sm text-ink shadow-sm outline-none transition focus:border-ink/30"
                        />
                        <div className="text-right text-xs text-ink-light/60">{summary.length}/{MAX_SUMMARY}</div>
                      </div>
                    </section>

                    <section ref={el => { stepSectionRefs.current[5] = el; }} className="min-h-full snap-start py-2">
                      <div className={`space-y-5 rounded-2xl p-1 transition-opacity ${activeStep === 5 ? 'opacity-100' : 'opacity-40'}`}>
                        <h4 className="font-serif text-xl font-bold text-ink">6. 预估阅读时长</h4>
                        <p className="text-sm text-ink-light">选一个大致的节奏，帮读者预判投入。留空也可继续。</p>

                        <div className="grid grid-cols-4 gap-2">
                          {[
                            { min: 1, label: '速览', icon: '⚡' },
                            { min: 2, label: '快读', icon: '📄' },
                            { min: 3, label: '小品', icon: '☕' },
                            { min: 5, label: '短文', icon: '📖' },
                            { min: 8, label: '中篇', icon: '📚' },
                            { min: 10, label: '长文', icon: '🔖' },
                            { min: 15, label: '深读', icon: '🌙' },
                            { min: 20, label: '沉浸', icon: '🧘' },
                          ].map(item => (
                            <button
                              key={item.min}
                              onClick={() => setReadTime(item.min)}
                              className={`flex flex-col items-center gap-1 rounded-xl border px-2 py-3 transition-all ${
                                readTime === item.min
                                  ? 'border-ink bg-ink text-white shadow-md scale-[1.02]'
                                  : 'border-black/10 bg-white text-ink hover:border-ink/30 hover:shadow-sm'
                              }`}
                            >
                              <span className="text-base leading-none">{item.icon}</span>
                              <span className="text-sm font-bold">{item.min} 分钟</span>
                              <span className={`text-[10px] ${readTime === item.min ? 'text-white/70' : 'text-ink-light'}`}>
                                {item.label}
                              </span>
                            </button>
                          ))}
                        </div>

                        {readTime && (
                          <div className="flex items-center justify-center gap-4 rounded-xl border border-black/5 bg-black/[0.02] px-4 py-3">
                            <button
                              onClick={() => setReadTime(Math.max(1, readTime - 1))}
                              className="flex h-8 w-8 items-center justify-center rounded-full border border-black/10 bg-white text-sm font-medium text-ink transition-colors hover:bg-black/5"
                            >
                              −
                            </button>
                            <span className="min-w-[80px] text-center font-serif text-2xl font-bold text-ink">
                              {readTime} <span className="text-sm font-normal text-ink-light">min</span>
                            </span>
                            <button
                              onClick={() => setReadTime(Math.min(60, readTime + 1))}
                              className="flex h-8 w-8 items-center justify-center rounded-full border border-black/10 bg-white text-sm font-medium text-ink transition-colors hover:bg-black/5"
                            >
                              +
                            </button>
                          </div>
                        )}
                      </div>
                    </section>

                    <section ref={el => { stepSectionRefs.current[6] = el; }} className="min-h-full snap-start py-2">
                      <div className={`space-y-5 rounded-2xl p-1 transition-opacity ${activeStep === 6 ? 'opacity-100' : 'opacity-40'}`}>
                        <h4 className="font-serif text-xl font-bold text-ink">最终确认</h4>
                        <p className="text-sm text-ink-light">选择保存草稿或正式发布。</p>

                        <div className="grid grid-cols-2 gap-2">
                          <button
                            onClick={() => setPublishIntent('draft')}
                            className={`rounded-xl border px-4 py-3 text-sm font-semibold transition-colors ${
                              publishIntent === 'draft'
                                ? 'border-ink bg-ink text-white'
                                : 'border-black/10 bg-white text-ink hover:border-ink/30'
                            }`}
                          >
                            存草稿
                          </button>
                          <button
                            onClick={() => setPublishIntent('publish')}
                            className={`rounded-xl border px-4 py-3 text-sm font-semibold transition-colors ${
                              publishIntent === 'publish'
                                ? 'border-ink bg-ink text-white'
                                : 'border-black/10 bg-white text-ink hover:border-ink/30'
                            }`}
                          >
                            正式发布
                          </button>
                        </div>

                        {publishIntent === 'draft' && (
                          <div className="rounded-xl border border-amber-100 bg-amber-50 px-4 py-3 text-sm text-amber-700">
                            草稿不会归属专栏，会进入个人草稿箱。
                          </div>
                        )}

                        {publishIntent === 'publish' && (
                          <div className="space-y-4 rounded-2xl border border-black/10 bg-white p-4">
                            {isLoadingWorkspaces ? (
                              <div className="flex items-center gap-2 rounded-xl border border-black/10 bg-black/[0.02] px-4 py-3 text-sm text-ink-light">
                                <span className="inline-block h-3.5 w-3.5 animate-spin rounded-full border-2 border-ink/30 border-t-ink" />
                                加载专栏中...
                              </div>
                            ) : workspaces.length > 0 ? (
                              <>
                                <label className="block text-xs font-semibold uppercase tracking-wider text-ink-light">
                                  <span className="mb-2 inline-flex items-center gap-1.5">
                                    <BookOpen className="h-3.5 w-3.5" />
                                    所属专栏
                                  </span>
                                  <select
                                    value={workspaceId ?? ''}
                                    onChange={e => setWorkspaceId(e.target.value ? Number(e.target.value) : null)}
                                    className="w-full rounded-xl border border-black/10 px-3 py-2.5 text-sm font-normal text-ink outline-none transition focus:border-ink/30"
                                  >
                                    {workspaces.map(item => (
                                      <option key={item.id} value={item.id}>
                                        {item.name}
                                      </option>
                                    ))}
                                  </select>
                                </label>

                                <div>
                                  <label className="mb-2 block text-xs font-semibold uppercase tracking-wider text-ink-light">可见性</label>
                                  <div className="grid grid-cols-2 gap-2">
                                    <button
                                      onClick={() => setIsPublic(1)}
                                      className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-medium transition-colors ${
                                        isPublic === 1
                                          ? 'border-ink bg-ink text-white'
                                          : 'border-black/10 bg-white text-ink-light hover:border-ink/30'
                                      }`}
                                    >
                                      <Globe className="h-4 w-4" />
                                      公开
                                    </button>
                                    <button
                                      onClick={() => setIsPublic(0)}
                                      className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-medium transition-colors ${
                                        isPublic === 0
                                          ? 'border-ink bg-ink text-white'
                                          : 'border-black/10 bg-white text-ink-light hover:border-ink/30'
                                      }`}
                                    >
                                      <Lock className="h-4 w-4" />
                                      私密
                                    </button>
                                  </div>

                                  {visibilityWarning && (
                                    <p className="mt-2 flex items-center gap-1.5 rounded-lg border border-amber-100 bg-amber-50 px-3 py-2 text-[12px] text-amber-700">
                                      <AlertTriangle className="h-3.5 w-3.5 shrink-0 text-amber-500" />
                                      {visibilityWarning}
                                    </p>
                                  )}
                                </div>
                              </>
                            ) : (
                              <div className="space-y-4 rounded-[1.5rem] border border-dashed border-black/10 bg-black/[0.02] px-4 py-5 text-sm text-ink-light">
                                <div>
                                  <p className="font-medium text-ink">你还没有专栏</p>
                                  <p className="mt-1">可以先直接发布，也可以现在创建一个专栏，创建成功后会自动选中。</p>
                                </div>
                                <div className="flex flex-wrap gap-2">
                                  <button
                                    onClick={() => {
                                      resetWorkspaceForm();
                                      setShowWorkspaceModal(true);
                                    }}
                                    className="rounded-full bg-ink px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-ink/90"
                                  >
                                    创建专栏
                                  </button>
                                  <button
                                    onClick={() => setWorkspaceId(null)}
                                    className="rounded-full border border-black/10 bg-white px-4 py-2 text-sm font-medium text-ink transition-colors hover:border-ink/30"
                                  >
                                    暂不创建，直接发布
                                  </button>
                                </div>
                              </div>
                            )}
                          </div>
                        )}

                      </div>
                    </section>
                  </div>

                  <div className="sticky bottom-0 flex items-center justify-between border-t border-black/5 bg-[#ece8de]/60 px-6 py-4 backdrop-blur-sm sm:px-8">
                    {activeStep === 0 ? (
                      <button
                        onClick={closeWizard}
                        className="rounded-full px-4 py-2 text-sm font-medium text-ink-light transition-colors hover:text-ink"
                      >
                        取消
                      </button>
                    ) : (
                      <button
                        onClick={goPrev}
                        className="inline-flex items-center gap-1 rounded-full px-4 py-2 text-sm font-medium text-ink-light transition-colors hover:text-ink"
                      >
                        <ArrowLeft className="h-4 w-4" />
                        上一步
                      </button>
                    )}

                    {activeStep < STEP_COUNT - 1 ? (
                      <button
                        onClick={goNext}
                        className="inline-flex items-center gap-2 rounded-full bg-ink px-6 py-2 text-sm font-semibold text-white shadow-md transition-all hover:scale-105 hover:bg-ink/90 active:scale-95"
                      >
                        下一步
                        <ArrowRight className="h-4 w-4" />
                      </button>
                    ) : (
                      <button
                        onClick={handleSubmitFinal}
                        disabled={loading || draftLoading}
                        className="rounded-full bg-accent px-6 py-2 text-sm font-semibold text-white shadow-md transition-all hover:scale-105 hover:bg-accent/90 active:scale-95 disabled:opacity-60"
                      >
                        {publishIntent === 'draft'
                          ? draftLoading
                            ? '存草稿中...'
                            : '确认存草稿'
                          : loading
                            ? '发布中...'
                            : '确认发布'}
                      </button>
                    )}
                  </div>
                  </div>
                </div>
              </div>

              <AnimatePresence>
                {completion && (
                  <motion.div
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    exit={{ opacity: 0 }}
                    className="absolute inset-0 z-20 flex items-center justify-center bg-[#f3f1ea]/85 backdrop-blur-sm"
                  >
                    <motion.div
                      initial={{ opacity: 0, y: 18, scale: 0.96 }}
                      animate={{ opacity: 1, y: 0, scale: 1 }}
                      className="flex w-[92%] max-w-md flex-col items-center rounded-3xl border border-black/10 bg-white p-6 text-center shadow-2xl"
                    >
                      <div className="mb-4 inline-flex h-12 w-12 items-center justify-center rounded-full bg-emerald-50 text-emerald-600">
                        <CheckCircle2 className="h-7 w-7" />
                      </div>
                      <div className="mb-5 overflow-hidden rounded-2xl border border-black/5 bg-slate-100">
                        {coverUrl ? (
                          <img src={coverUrl} alt="preview" className="h-36 w-64 object-cover" />
                        ) : (
                          <div className="flex h-36 w-64 items-center justify-center text-ink-light/50">
                            <Image className="h-7 w-7" />
                          </div>
                        )}
                      </div>
                      <h4 className="text-xl font-bold text-ink">{completion.title}</h4>
                      <p className="mt-2 text-sm text-ink-light">{completion.subtitle}</p>
                    </motion.div>
                  </motion.div>
                )}
              </AnimatePresence>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </motion.div>
  );
}
