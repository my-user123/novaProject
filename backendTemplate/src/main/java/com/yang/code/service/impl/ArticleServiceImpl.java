package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.ArticleCursorSearchDTO;
import com.yang.code.domain.dto.ArticleDetailDTO;
import com.yang.code.domain.dto.ArticleDraftDTO;
import com.yang.code.domain.dto.ArticlePublishDTO;
import com.yang.code.domain.entity.*;
import com.yang.code.domain.vo.ArticleCursorPageVO;
import com.yang.code.domain.vo.ArticleDetailVO;
import com.yang.code.domain.vo.ArticleFeedVO;
import com.yang.code.mapper.ArticleMapper;
import com.yang.code.service.*;
import io.jsonwebtoken.lang.Collections;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.yang.code.common.constant.RedisKeyConstants.*;

/**
 * 文章服务实现类
 *
 * @author yang
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper, Article>
        implements ArticleService {
    /**
     * 前端站点基地址（例如：http://xxx.xxx.xxx.xxx:3000 或 https://your-domain.com）。
     */
    @Value("${app.share.base-url:http://localhost:3000}")
    private String shareBaseUrl;

    /**
     * 文章详情路径模板，默认对应前端路由 /post/{id}。
     */
    @Value("${app.share.article-path-template:/post/%d}")
    private String articlePathTemplate;

    private final UserService userService;
    private final ArticleStatService articleStatService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final UserFollowService userFollowService;
    private final ArticleTagService articleTagService;
    private final TagService tagService;
    private final ArticleLikeService articleLikeService;
    private final FavoriteItemService favoriteItemService;
    private final CategoryService categoryService;
    private final WorkspaceService workspaceService;
    @Resource(name = "asyncPool") // 按名字注入
    private Executor asyncPool;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publish(ArticlePublishDTO dto) {
        log.info("用户现在正在发布文章");
        Long currentUserId = SecurityUtils.getCurrentUserId();
        Long categoryId = dto.getCategoryId();
        String title = dto.getTitle();
        String summary = dto.getSummary();
        String content = dto.getContent();
        String coverUrl = dto.getCoverUrl();
        Integer readTime = dto.getReadTime();
        List<String> tags = dto.getTags();
        Long workspaceId = dto.getWorkspaceId();
        Integer publicOfArticle = dto.getPublicOfArticle();
        Workspace workspace = validateWorkspaceOwnership(workspaceId, currentUserId);
        int finalVisibility = workspace == null
                ? publicOfArticle
                : Math.min(publicOfArticle, workspace.getIsPublic());
        // 新建一篇文章
        Article article = new Article();
        article.setAuthorId(currentUserId);
        article.setCategoryId(categoryId);
        article.setTitle(title);
        article.setSummary(summary);
        article.setCoverUrl(coverUrl);
        article.setContent(content);
        article.setWorkspaceId(workspaceId);
        if (readTime == null) {
            article.calcReadTime();
        } else {
            article.setReadTime(readTime);
        }
        article.setStatus(1);
        // 先把文章保存了 然后 拿到文章的id
        // 主键回显 : 不是看返回值 而是把主键的值直接set到这个对象上
        // 返回的是 受影响的行数
        article.setIsPublic(finalVisibility);
        boolean flag = this.save(article);
        if (!flag) {
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR.getCode(), "文章发布失败，请稍后重试");
        }
        // 真正的主键回显
        Long articleId = article.getId();
        // tags--->List<Long> tagsId 根据string ---tag表中查询 string有没有 有就直接用 没有的话就添加
        List<Long> tagIdList = new ArrayList<>();
        if (tags != null && !tags.isEmpty()) {
            // 批量查询
            List<Tag> existingTags = tagService.list(new LambdaQueryWrapper<Tag>().in(Tag::getName, tags));
            // 把查出来的存在的标签名放到一个 Set 里，方便后续判断（内存判断极快）
            Set<String> existingTagNames = existingTags.stream().map(Tag::getName).collect(Collectors.toSet());

            // 把存在的标签 ID 先加入结果集
            existingTags.forEach(tag -> tagIdList.add(tag.getId()));

            // 2. 【内存比对】找出哪些是完全不存在的新标签
            List<Tag> newTagsToInsert = new ArrayList<>();
            for (String tagName : tags) {
                if (!existingTagNames.contains(tagName)) {
                    Tag newTag = new Tag();
                    newTag.setName(tagName);
                    newTag.setUseCount(0);
                    newTagsToInsert.add(newTag);
                }
            }
            // 3. 【批量插】如果有新标签，一次性批量插入！
            if (!newTagsToInsert.isEmpty()) {
                tagService.saveBatch(newTagsToInsert);
                // 批量插入后，MyBatis-Plus 依然会自动把生成的 ID 回填到 newTagsToInsert 的对象里
                newTagsToInsert.forEach(tag -> tagIdList.add(tag.getId()));
            }
        }
        // 得到了一个完整的这个文章使用的tag的id tagIdList
        // 现在：向关联表ArticleTag里面插入若干条数据
        articleTagService.newPublish(articleId, tagIdList);
        // 使用次数全部加1
        tagService.updateCountList(tagIdList, 1);
        // 同步创建统计行（必须有统计行，否则 LEFT JOIN 时数据缺失）
        ArticleStat stat = new ArticleStat();
        stat.setArticleId(article.getId());
        articleStatService.save(stat);
        // 同步专栏信息
        if (workspaceId != null) {
            // 专栏下的文章数量+1
            boolean result = workspaceService.incrementArticleCount(workspaceId);
            if (!result) {
                throw new CustomException(ResultCode.SERVICE_UNAVAILABLE.getCode(),
                        "发布失败，请稍后重试");
            }
        }
        log.info("文章发布成功: id={}, title={}", article.getId(), article.getTitle());
        // 执行redis的相关命令：
        // 这个文章的作者的统计数据：文章数+1
        redisTemplate.opsForSet().add(USER_DIRTY_SET, String.valueOf(currentUserId));
        redisTemplate.opsForHash().increment(RedisKeyConstants.userDelta(currentUserId),
                "article_count", 1);
        // userStats 仅在展示缓存存在时才做增量更新，避免无意义回填。
        if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.userStats(currentUserId)))) {
            redisTemplate.opsForHash().increment(RedisKeyConstants.userStats(currentUserId),
                    "article_count", 1);
        }
        return articleId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveDraft(ArticleDraftDTO dto) {
        String title = dto.getTitle();
        String summary = dto.getSummary();
        String content = dto.getContent();
        Long categoryId = dto.getCategoryId();
        Integer readTime = dto.getReadTime();
        String coverUrl = dto.getCoverUrl();


        log.info("用户正在存草稿");
        Article article = new Article();
        article.setAuthorId(SecurityUtils.getCurrentUserId());
        article.setStatus(0); // 强制为草稿
        article.setTitle(title);
        article.setContent(content);
        article.setSummary(summary);
        article.setCategoryId(categoryId);
        article.setWorkspaceId(null);
        // 草稿 ： 可读性只能为私密
        article.setIsPublic(0);
        article.setCoverUrl(coverUrl);
        article.setReadTime(readTime);

        boolean flag = this.save(article);
        if (!flag) {
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR.getCode(), "存草稿失败，请稍后重试");
        }
        Long articleId = article.getId();
        // 存草稿的话 标签我们不处理 因为还不是真正的文章
        log.info("草稿保存成功: id={}", articleId);
        return articleId;
    }

    /**
     * 用户删除某篇文章
     *
     * @param articleId 文章id
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long articleId) {
        // ===== 前置校验 =====
        Long currentUserId = SecurityUtils.getCurrentUserId();
        Article article = this.getById(articleId);
        if (article == null) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "文章不存在");
        }
        if (!article.getAuthorId().equals(currentUserId)) {
            throw new CustomException("只能删除自己的文章");
        }

        // ===== 第一步：逻辑删除文章主表 =====
        boolean result = this.removeById(articleId);
        if (!result) {
            throw new CustomException(ResultCode.SERVICE_UNAVAILABLE.getCode(), "删除失败，请稍后重试");
        }

        // ===== 第二步：删除文章统计数据（DB） + 清理 Redis 相关 key =====
        // 删除 DB 里这篇文章的统计记录
        boolean remove = articleStatService.remove(new LambdaQueryWrapper<ArticleStat>()
                .eq(ArticleStat::getArticleId, articleId));
        if (!remove) {
            throw new CustomException(ResultCode.SERVICE_UNAVAILABLE.getCode(), "删除失败，请稍后重试");
        }
        // 同步清理 Redis，防止定时任务把已删除文章的 delta 同步到 DB（避免一次无意义的 DB IO）
        // 从脏数据桶移除（这篇文章已删，不需要再同步）
        redisTemplate.opsForSet().remove(RedisKeyConstants.POST_DIRTY_SET, articleId);
        // 清理展示缓存
        redisTemplate.delete(RedisKeyConstants.postStats(articleId));
        // 清理增量数据
        redisTemplate.delete(RedisKeyConstants.postDelta(articleId));
        // postStatsNull 正常情况下不存在（文章存在才能删，穿透标记不会被写入）
        // 保险起见一并清理，delete 对不存在的 key 是 noop，没有副作用
        redisTemplate.delete(RedisKeyConstants.postStatsNull(articleId));

        // ===== 第三步：专栏文章数 -1（如果这篇文章属于某个专栏）=====
        Long workspaceId = article.getWorkspaceId();
        if (workspaceId != null) {
            // 内部使用 setSql("article_count = article_count - 1")，数据库原子操作，并发安全
            boolean flag = workspaceService.decrementArticleCount(workspaceId);
            if (!flag) {
                throw new CustomException(ResultCode.SERVICE_UNAVAILABLE.getCode(), "删除失败，请稍后重试");
            }
        }

        // ===== 第四步：更新作者统计数据（文章数 -1）=====

        // 将当前用户 id 加入脏数据桶，告诉定时任务：这个用户的数据需要同步到 DB
        // SADD 幂等，Set 不存在会自动创建，不需要提前判断 key 是否存在
        redisTemplate.opsForSet().add(USER_DIRTY_SET, String.valueOf(currentUserId));

        // 记录增量 -1 到 user:delta（定时任务用这个做增量同步）
        // HINCRBY key 不存在时自动创建，初始值为 0，0 + (-1) = -1，不需要判断 key 是否存在
        redisTemplate.opsForHash().increment(
                RedisKeyConstants.userDelta(currentUserId), "article_count", -1);

        // 更新 user:stats 展示缓存（只有 key 存在时才操作）
        // key 不存在说明被 LRU 淘汰了，不需要重新加载，等用户下次查询时懒加载即可
        // 使用 HINCRBY 原子操作，避免 get + put 之间的并发覆盖问题
        // userStats 仅在展示缓存存在时才做增量更新，避免无意义回填。
        if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.userStats(currentUserId)))) {
            redisTemplate.opsForHash().increment(
                    RedisKeyConstants.userStats(currentUserId), "article_count", -1);
        }

        // ===== 第五步：清理文章标签相关数据 =====
        // 查出这篇文章关联的所有 tagId
        List<Long> tagIds = articleTagService.list(new LambdaQueryWrapper<ArticleTag>()
                        .eq(ArticleTag::getArticleId, articleId))
                .stream()
                .map(ArticleTag::getTagId)
                .distinct()
                .toList();
        if (!tagIds.isEmpty()) {
            // 删除 article_tag 关联表中的记录
            articleTagService.deleteByArticleId(articleId);
            // Tag 表对应的使用次数 -1
            tagService.updateCountList(tagIds, -1);
        }
    }

    /**
     * 搜索帖子的列表 并且返回给前端
     * 需要封装
     * 多表查询
     *
     * @param articleCursorSearchDTO 前端传递过来的参数
     * @return 返回给前端的帖子的列表
     */
    @Override
    public ArticleCursorPageVO search(ArticleCursorSearchDTO articleCursorSearchDTO) {
        String searchText = articleCursorSearchDTO.getSearchText();
        Integer categoryId = articleCursorSearchDTO.getCategoryId();
        Double cursorScore = articleCursorSearchDTO.getCursorScore();
        Long cursorId = articleCursorSearchDTO.getCursorId();
        Integer size = articleCursorSearchDTO.getSize();

        // 规范化构建 Redis Key (建议将前缀提取为常量，如 ARTICLE_FEED_CACHE_PREFIX)
        // 格式: feed:cat_{id}:score_{score}:id_{id}:size_{size}

        String redisKey = String.format(
                ARTICLE_SEARCH_PREFIX + "category_%s:score_%s:id_%s:size_%d",
                categoryId == null ? "all" : categoryId,
                cursorScore == null ? "0" : cursorScore,
                cursorId == null ? "0" : cursorId,
                size);
        String emptyRedisFlag = redisKey + ":null:";
        // 第0步： 先去redis里面进行查询
        if (!StringUtils.hasText(searchText)) {
            // 用户没有输入关键词 ，去redis里面查询
            if (Boolean.TRUE.equals(redisTemplate.hasKey(emptyRedisFlag))) {
                ArticleCursorPageVO emptyResult = new ArticleCursorPageVO();
                emptyResult.setList(Collections.emptyList());
                emptyResult.setHasMore(false);
                return emptyResult;
            }
            Object cachedData = redisTemplate.opsForValue().get(redisKey);
            if (cachedData instanceof ArticleCursorPageVO articleCursorPageVO) {
                // 缓存命中真正的数据，直接返回
                return articleCursorPageVO;
            }
        }

        // 第一步：双表联查 article + article_stat，游标分页 跨表排序
        // 防御性转成可变List
        Long currentUserId = SecurityUtils.getCurrentUserIdSafely();
        // 这里是从数据库里面查询文章的数据信息
        List<ArticleFeedVO> voList = new ArrayList<>(
                this.getBaseMapper().searchWithCursor(
                        currentUserId,
                        searchText,
                        categoryId,
                        cursorScore,
                        cursorId,
                        // 额外多传入一个，作为哨兵
                        size + 1));
        // 优化：短路机制
        // redis里面没有，去查数据库，数据库里面也没有--->真的没有，在redis里面添加特殊标记并且设置TTL
        if (voList.isEmpty()) {
            // 直接返回空
            ArticleCursorPageVO emptyResult = new ArticleCursorPageVO();
            emptyResult.setList(Collections.emptyList());
            emptyResult.setHasMore(false);
            if (!StringUtils.hasText(searchText)) {
                // 存空标记，防止下次继续穿透到DB
                redisTemplate.opsForValue().set(emptyRedisFlag, "1", 60, TimeUnit.SECONDS);
            }
            return emptyResult;
        }
        // 获取这些文章的所有的分类id
        List<Long> categoryIds = voList.stream().map(ArticleFeedVO::getCategoryId).distinct().toList();
        // 根据这些分类id  找到对应的分类对应的名字
        Map<Long, String> categoryNamesByIds = categoryService.getCategoryNamesByIds(categoryIds);

        // 第二步：提取所有 authorId，去重后一次性批量查 user（只查一次，不重复调用）
        List<Long> authorIds = voList.stream()
                // 取出集合中的对象的某一列属性
                .map(ArticleFeedVO::getAuthorId)
                // 去重
                .distinct()
                .toList();

        // 第二步：Cache-Aside 批量查作者信息
        // 1) 先批量从 Redis 查（key =USER_INFO_PREFIX + {userId}）
        Map<Long, User> userMap = new HashMap<>();
        List<Long> missIds = new ArrayList<>(); // Redis 未命中的 id

        // 批量查询 而不是 对于每一条数据 我们都去查询
        // 构建批量查询的redisKey的集合
        List<String> userCacheKeys = authorIds.stream().map(id -> USER_INFO_PREFIX + id).toList();
        // 批量从redis里面查询 一次网络请求
        List<Object> cachedUsers = redisTemplate.opsForValue().multiGet(userCacheKeys);
        // 代码的健壮 还是检查一下吧
        if (cachedUsers == null) {
            missIds = new ArrayList<>(authorIds);
        } else {
            for (int i = 0; i < cachedUsers.size(); i++) {
                Object cachedUser = cachedUsers.get(i);
                if (cachedUser instanceof User u) {
                    userMap.put(u.getId(), u); // Redis 命中
                } else {
                    missIds.add(authorIds.get(i)); // null → 未命中
                }
            }
        }

        if (!missIds.isEmpty()) {
            // 去查询数据库 然后把这些原本缺失的作者的信息 加入到redis当中
            List<User> missingUsers = userService.listByIds(missIds);
            // 把缺失的作者的信息 加入到userMap 中
            missingUsers.forEach(u -> userMap.put(u.getId(), u));
            // 每页最多 size 个作者，直接逐条写入即可（Pipeline 对小批量无明显收益）
            missingUsers
                    .forEach(u -> redisTemplate.opsForValue().set(USER_INFO_PREFIX + u.getId(), u, 12, TimeUnit.HOURS));
        }

        // 第三步：直接在现有 VO 上补充相关字段
        voList.forEach(vo -> {
            // vo 就是 voList 里的某一个
            User author = userMap.get(vo.getAuthorId());
            String categoryName = categoryNamesByIds.get(vo.getCategoryId());
            if (author != null && StringUtils.hasText(categoryName)) {
                // 不创建新对象，直接在原对象上补充 author 字段
                vo.setAuthorName(author.getUsername());
                vo.setAuthorAvatar(author.getAvatar());
                vo.setCategoryName(categoryName);
            }
        });

        // 第四步：组装游标分页响应
        Boolean hasMore;
        if (voList.size() > size) {
            hasMore = Boolean.TRUE;
            // 移除最后那个“哨兵”元素，保证返回给前端的只有 size 条
            voList.remove(voList.size() - 1);
        } else {
            // 没有更多
            hasMore = Boolean.FALSE;
        }
        // 返回给前端的热度分游标
        Double nextCursorScore = hasMore ? voList.get(voList.size() - 1).getHotScore() : null;
        // 返回给前端的id游标=这一批数据的最后一条记录的id值
        Long nextCursorId = hasMore ? voList.get(voList.size() - 1).getId() : null;

        ArticleCursorPageVO result = new ArticleCursorPageVO();
        result.setList(voList);
        result.setNextCursorScore(nextCursorScore);
        result.setNextCursorId(nextCursorId);
        result.setHasMore(hasMore);

        // 用 setIfAbsent 代替 set：只有 Key 不存在时才写入
        // 防止多个线程同时回填时重复写，但不阻塞
        if (!StringUtils.hasText(searchText)) {
            redisTemplate.opsForValue().setIfAbsent(redisKey, result, 5, TimeUnit.MINUTES);
        }
        return result;
    }

    /**
     * 这个是一对一的 不需要用到联查 可以顺序的查
     *
     * @param articleDetailDTO dto数据
     * @return ArticleDetailVO
     */
    @Override
    public ArticleDetailVO detail(ArticleDetailDTO articleDetailDTO) {
        Long articleId = articleDetailDTO.getArticleId();

        // 1. 查文章，加 null 保护
        Article article = this.getById(articleId);
        if (article == null) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "文章不存在，看看其它的吧");
        }
        // 当前登录的用户情况
        // 内存操作，不用异步 从本地的ThreadLocal里面取 是内存操作
        Long currentUserId = SecurityUtils.getCurrentUserIdSafely();
        boolean authenticated = SecurityUtils.isAuthenticated();
        validateDetailAccess(article, currentUserId);
        // 2.作者id
        Long authorId = article.getAuthorId();
        Long categoryId = article.getCategoryId();
        // 文章的基本信息 article get了--->拿到文章的id 和 文章的作者的id
        // 下面的a和b可以同步执行 现在是顺序执行--->CompletableFuture.supplyAsync()
        // a.文章的统计数据信息 根据文章的id
        // b. 文章的作者的信息 根据文章的作者的id
        // 并行执行
        // (1)查询用户信息
        CompletableFuture<User> authorFuture = CompletableFuture.supplyAsync(
                () -> {
                    User author = userService.getById(authorId);
                    // 在CompletableFuture.supplyAsync 里面抛出的异常
                    // 会被包装成CompletionException 异常 在外面的时候要进行异常解包
                    if (author == null)
                        throw new CustomException(ResultCode.USER_NOT_FOUND);
                    return author;
                }, asyncPool);
        // (2) 查询文章的分类信息
        CompletableFuture<String> categoryNameFuture = CompletableFuture.supplyAsync(
                () -> categoryService.getCategoryNameById(categoryId), asyncPool);

        // (3) 查询文章对应的标签信息 tag表和ArticleTag表 两张表做联查
        // 得到List<String>
        CompletableFuture<List<String>> tagNamesFuture = CompletableFuture.supplyAsync(
                () -> {
                    // 4. 查 tags
                    List<Long> tagsIds = articleTagService.listTagIdsByArticleId(articleId);
                    if (tagsIds == null || tagsIds.isEmpty()) {
                        // 返回一个空数据
                        return List.of();
                    }
                    // 根据标签的id 去查询对应的标签名字
                    return tagService.listTagNameByIds(tagsIds);
                }, asyncPool);

        // (4)查询文章的数据表现
        CompletableFuture<ArticleStat> articleStatFuture = CompletableFuture.supplyAsync(
                () -> {
                    // 草稿不参与公开统计流程，可能没有统计行；详情页按 0 展示即可。
                    if (Objects.equals(article.getStatus(), 0)) {
                        return null;
                    }
                    // 已发布文章正常读取统计；若统计缺失则回退为 0，避免前端因历史脏数据报错。
                    return articleStatService.ensureArticleStatInRedis(articleId).orElse(null);
                },
                asyncPool);

        // (5)查询互动状态
        CompletableFuture<Boolean> isFollowingFuture = CompletableFuture.supplyAsync(
                () -> authenticated && userFollowService.checkIsFollowed(currentUserId, authorId), asyncPool);

        CompletableFuture<Boolean> isLikedFuture = CompletableFuture.supplyAsync(
                () -> authenticated && articleLikeService.isLiked(articleId, currentUserId), asyncPool);

        CompletableFuture<Boolean> isCollectedFuture = CompletableFuture.supplyAsync(
                () -> authenticated && favoriteItemService.isCollected(articleId, currentUserId), asyncPool);

        // 等所有并行任务完成
        // allOf.join()会等待所有任务都执行结束，然后才 一一 抛出 CompletionException(如果有的话)
        try {
            CompletableFuture.allOf(
                    authorFuture, categoryNameFuture,
                    isFollowingFuture, isLikedFuture, isCollectedFuture,
                    tagNamesFuture, articleStatFuture).join();
        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CustomException ce) {
                // 如果真的其中某个任务 抛出了异常 也就是执行了下面这句代码
                throw ce; // 业务异常正常透传，被全局异常处理器捕获，前端能看到具体原因
            }
            // 其他异常兜底，不能让它静默失败
            throw new CustomException(ResultCode.INTERNAL_SERVER_ERROR.getCode(), "查询失败，请稍后重试");
        }

        // 上面有任何一个throw动作发生的话，停止执行，下面的代码不会被执行

        // 取结果（join()不会再阻塞，已经完成了）
        User author = authorFuture.join();
        String categoryName = categoryNameFuture.join();
        boolean isFollowing = isFollowingFuture.join();
        boolean isLiked = isLikedFuture.join();
        boolean isCollected = isCollectedFuture.join();
        List<String> tagNames = tagNamesFuture.join();
        ArticleStat articleStat = articleStatFuture.join();

        // 用户点击了某一篇帖子 查看详情 然后这时候就是关于帖子的redis的三件套进行更新
        // 用户自己看自己的帖子的详情的话 不算
        if (!authorId.equals(currentUserId)) {
            redisTemplate.opsForSet().add(POST_DIRTY_SET, String.valueOf(articleId));
            redisTemplate.opsForHash().increment(RedisKeyConstants.postDelta(articleId), "view_count", 1);
            if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.postStats(articleId)))) {
                redisTemplate.opsForHash().increment(RedisKeyConstants.postStats(articleId), "view_count", 1);
            }
        }


        // 组装返回给前端的信息
        ArticleDetailVO articleDetailVO = new ArticleDetailVO();
        articleDetailVO.setId(articleId);
        articleDetailVO.setAuthorId(authorId);
        articleDetailVO.setAuthorName(author.getUsername());
        articleDetailVO.setAuthorAvatar(author.getAvatar());
        articleDetailVO.setCategoryId(article.getCategoryId());
        articleDetailVO.setCategoryName(categoryName);
        articleDetailVO.setCoverUrl(article.getCoverUrl());
        articleDetailVO.setTitle(article.getTitle());
        articleDetailVO.setSummary(article.getSummary());
        articleDetailVO.setContent(article.getContent());
        articleDetailVO.setCreateTime(article.getCreateTime());
        articleDetailVO.setReadTime(article.getReadTime());
        articleDetailVO.setTags(tagNames);
        articleDetailVO.setIsLiked(isLiked);
        articleDetailVO.setIsCollected(isCollected);
        articleDetailVO.setIsFollowed(isFollowing);
        articleDetailVO.setLikeCount(articleStat == null ? 0 : articleStat.getLikeCount());
        articleDetailVO.setCollectCount(articleStat == null ? 0 : articleStat.getFavoriteCount());
        articleDetailVO.setCommentCount(articleStat == null ? 0 : articleStat.getCommentCount());
        articleDetailVO.setViewCount(articleStat == null ? 0 : articleStat.getViewCount());
        return articleDetailVO;
    }

    @Override
    public Integer resolveVisibilityConflict(Long workSpaceId, Integer articleVisibility) {
        // 1. 如果文章没有挂载到任何专栏，直接返回用户期望的可见性，不存在冲突
        if (workSpaceId == null || workSpaceId <= 0) {
            return articleVisibility;
        }
        Workspace workspace = validateWorkspaceOwnership(workSpaceId, SecurityUtils.getCurrentUserId());
        Integer isPublic = workspace.getIsPublic();
        /**
         * 专栏 文章
         * 0 0 可以 0
         * 0 1 不可以----》 文章的权限 不能大于 专栏的权限 0
         * 1 0 可以 0
         * 1 1 可以 1
         */
        // 返回最终安全、合法的可见性给前端
        return Math.min(articleVisibility, isPublic);
    }

    @Override
    public String getShareUrl(Long articleId) {
        if (articleId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST.getCode(), "文章ID不能为空");
        }

        // 仅允许分享“已发布且公开”的文章，避免私密内容被外链传播。
        Article article = this.getById(articleId);
        if (article == null || !Objects.equals(article.getStatus(), 1) || !Objects.equals(article.getIsPublic(), 1)) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "文章不存在或不可分享");
        }

        // 组装前端可访问链接：base-url + article-path-template。
        String baseUrl = shareBaseUrl;
        if (!StringUtils.hasText(baseUrl)) {
            baseUrl = "http://localhost:3000";
        }
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }

        String pathTemplate = articlePathTemplate;
        if (!StringUtils.hasText(pathTemplate)) {
            pathTemplate = "/post/%d";
        }
        String articlePath = String.format(pathTemplate, articleId);
        if (!articlePath.startsWith("/")) {
            articlePath = "/" + articlePath;
        }
        return baseUrl + articlePath;
    }

    private void validateDetailAccess(Article article, Long currentUserId) {
        boolean isAuthor = currentUserId != null && Objects.equals(article.getAuthorId(), currentUserId);
        // 草稿：仅作者本人可查看。
        if (Objects.equals(article.getStatus(), 0)) {
            if (!isAuthor) {
                throw new CustomException(ResultCode.NOT_FOUND.getCode(), "文章不存在，看看其它的吧");
            }
            return;
        }
        // 仅允许查看“已发布”文章；其他状态统一按不存在处理。
        if (!Objects.equals(article.getStatus(), 1)) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "文章不存在，看看其它的吧");
        }
        // 已发布但私密：仅作者本人可查看。
        if (!Objects.equals(article.getIsPublic(), 1) && !isAuthor) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "文章不存在，看看其它的吧");
        }
    }

    private Workspace validateWorkspaceOwnership(Long workspaceId, Long currentUserId) {
        if (workspaceId == null || workspaceId <= 0) {
            return null;
        }
        Workspace workspace = workspaceService.getById(workspaceId);
        if (!Objects.equals(workspace.getUserId(), currentUserId)) {
            throw new CustomException(ResultCode.FORBIDDEN.getCode(), "只能将文章发布到自己的专栏");
        }
        return workspace;
    }

}
