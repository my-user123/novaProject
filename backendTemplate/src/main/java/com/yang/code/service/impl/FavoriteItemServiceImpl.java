package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.ArticleCollectDTO;
import com.yang.code.domain.entity.Article;
import com.yang.code.domain.entity.FavoriteFolder;
import com.yang.code.domain.entity.FavoriteItem;
import com.yang.code.domain.vo.ProfileSimpleArticleVO;
import com.yang.code.mapper.ArticleMapper;
import com.yang.code.mapper.FavoriteItemMapper;
import com.yang.code.mq.producer.CollectProducer;
import com.yang.code.service.ArticleStatService;
import com.yang.code.service.CategoryService;
import com.yang.code.service.FavoriteFolderService;
import com.yang.code.service.FavoriteItemService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 收藏明细服务实现类
 *
 * @author yang
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FavoriteItemServiceImpl extends ServiceImpl<FavoriteItemMapper, FavoriteItem>
        implements FavoriteItemService {

    private final FavoriteFolderService favoriteFolderService;
    private final CollectProducer collectProducer;
    private final ArticleMapper articleMapper;
    private final CategoryService categoryService;
    private final ArticleStatService articleStatService;

    private FavoriteItem findCollectionRecord(Long articleId, Long userId) {
        LambdaQueryWrapper<FavoriteItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FavoriteItem::getUserId, userId);
        wrapper.eq(FavoriteItem::getArticleId, articleId);
        return this.getOne(wrapper);
    }

    // 简单点 可以直接从数据库里面进行查询
    @Override
    public boolean isCollected(Long articleId, Long userId) {
        // 链式调用，底层执行 SELECT 1，性能极其拉满
        return this.lambdaQuery()
                .eq(FavoriteItem::getUserId, userId)
                .eq(FavoriteItem::getArticleId, articleId)
                .exists();
    }


    /**
     * 1=收藏 0=取消收藏
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleCollect(ArticleCollectDTO dto) {
        Long articleId = dto.getArticleId();
        Long folderId = dto.getFolderId();
        Integer action = dto.getAction();
        Long currentUserId = SecurityUtils.getCurrentUserId();
        FavoriteItem existingItem = findCollectionRecord(articleId, currentUserId);
        boolean collected = existingItem != null;
        Long realFolderId;
        if (action == 1) {
            // 收藏的动作
            if (collected) {
                return true;
            }
            // 收藏时先校验收藏夹归属，再进入 MQ 异步落库。
            validateFolderOwnership(folderId, currentUserId);
            // collected == false  执行收藏动作
            realFolderId = folderId;
        } else {
            // action==0 取消收藏的动作
            if (!collected) {
                return false;
            }
            // 执行取消收藏的动作  这里要把这篇文章原来的属于的收藏夹id 查出来 交给mq处理
            // 这个 realFolderId 的 这个下面的文章数量 即将-1
            realFolderId = existingItem.getFolderId();
        }
        // 收藏关系与统计都在消费者端落库成功后更新，避免请求端先改缓存造成漂移。
        collectProducer.sendCollectEvent(currentUserId, articleId, action, realFolderId);
        return action == 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignToFolder(Long articleId, Long currentUserId, Long folderId) {
        FavoriteFolder folder = validateFolderOwnership(folderId, currentUserId);
        FavoriteItem favoriteItem = this.getOne(new LambdaQueryWrapper<FavoriteItem>()
                .eq(FavoriteItem::getArticleId, articleId)
                .eq(FavoriteItem::getUserId, currentUserId));

        if (favoriteItem == null) {
            // 数据库中没有的话
            // collect(folder.getId(), articleId, currentUserId);
            FavoriteItem favoriteItem1 = new FavoriteItem();
            favoriteItem1.setFolderId(folderId);
            favoriteItem1.setArticleId(articleId);
            favoriteItem1.setUserId(currentUserId);
            this.save(favoriteItem1);
            incrementFolderCount(folder.getId());
            return;
        }

        // 数据库中有的话
        Long oldFolderId = favoriteItem.getFolderId();
        if (oldFolderId != null) {
            decrementFolderCount(oldFolderId);
        }
        if (folder.getId().equals(oldFolderId)) {
            return;
        }
        FavoriteItem favoriteItem1 = new FavoriteItem();
        favoriteItem1.setFolderId(folderId);
        favoriteItem1.setId(favoriteItem.getId());
        this.updateById(favoriteItem1);
        incrementFolderCount(folder.getId());
    }

    /**
     * 查询当前用户某个收藏夹下的文章列表。
     */
    @Override
    public List<ProfileSimpleArticleVO> listMyFolderArticles(Long currentUserId, Long folderId) {
        if (currentUserId == null || folderId == null) {
            throw new CustomException(ResultCode.BAD_REQUEST);
        }
        // 仅允许查看自己的收藏夹内容。
        validateFolderOwnership(folderId, currentUserId);

        List<FavoriteItem> favoriteItems = this.list(new LambdaQueryWrapper<FavoriteItem>()
                .eq(FavoriteItem::getUserId, currentUserId)
                .eq(FavoriteItem::getFolderId, folderId)
                .orderByDesc(FavoriteItem::getCreateTime)
                .orderByDesc(FavoriteItem::getId));
        if (favoriteItems.isEmpty()) {
            return List.of();
        }

        List<Long> articleIds = favoriteItems.stream()
                .map(FavoriteItem::getArticleId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (articleIds.isEmpty()) {
            return List.of();
        }

        Map<Long, Article> articleMap = articleMapper.selectBatchIds(articleIds).stream()
                .collect(Collectors.toMap(Article::getId, item -> item, (a, b) -> a));
        Set<Long> categoryIds = articleMap.values().stream()
                .map(Article::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> categoryNamesByIds = categoryIds.isEmpty()
                ? Collections.emptyMap()
                : categoryService.getCategoryNamesByIds(new ArrayList<>(categoryIds));

        Map<Long, Map<String, Object>> statMap = articleStatService.ensureArticleStatInRedis(articleIds)
                .orElse(Collections.emptyMap());

        List<ProfileSimpleArticleVO> result = new ArrayList<>();
        for (Long articleId : articleIds) {
            Article article = articleMap.get(articleId);
            if (article == null) {
                continue;
            }
            // 收藏列表仅返回“仍可访问”的文章：公开文章，或当前用户自己的私密文章。
            if (!Integer.valueOf(1).equals(article.getStatus())) {
                continue;
            }
            boolean visibleToCurrent = Integer.valueOf(1).equals(article.getIsPublic())
                    || currentUserId.equals(article.getAuthorId());
            if (!visibleToCurrent) {
                continue;
            }

            ProfileSimpleArticleVO vo = new ProfileSimpleArticleVO();
            vo.setId(article.getId());
            vo.setTitle(article.getTitle());
            vo.setCoverUrl(article.getCoverUrl());
            vo.setSummary(article.getSummary());
            vo.setAuthorId(article.getAuthorId());
            vo.setCreateTime(article.getCreateTime());
            vo.setReadTime(article.getReadTime());
            vo.setIsTop(article.getIsTop());
            vo.setCategoryId(article.getCategoryId());
            vo.setWorkspaceId(article.getWorkspaceId());
            vo.setCategoryName(categoryNamesByIds.get(article.getCategoryId()));

            Map<String, Object> oneStat = statMap.get(article.getId());
            vo.setLikeCount(oneStat == null ? 0 : toLong(oneStat.get("like_count")));
            vo.setViewCount(oneStat == null ? 0 : toLong(oneStat.get("view_count")));
            vo.setCollectCount(oneStat == null ? 0 : toLong(oneStat.get("collect_count")));
            vo.setCommentCount(oneStat == null ? 0 : toLong(oneStat.get("comment_count")));
            result.add(vo);
        }
        return result;
    }

    private FavoriteFolder validateFolderOwnership(Long folderId, Long currentUserId) {
        if (folderId == null) {
            return null;
        }
        FavoriteFolder folder = favoriteFolderService.getById(folderId);
        if (folder == null) {
            throw new CustomException(ResultCode.NOT_FOUND.getCode(), "收藏夹不存在");
        }
        if (!folder.getUserId().equals(currentUserId)) {
            throw new CustomException(ResultCode.FORBIDDEN.getCode(), "只能操作自己的收藏夹");
        }
        return folder;
    }

    private void incrementFolderCount(Long folderId) {
        LambdaUpdateWrapper<FavoriteFolder> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(FavoriteFolder::getId, folderId);
        updateWrapper.setSql("article_count = article_count + 1");
        favoriteFolderService.update(updateWrapper);
    }

    private void decrementFolderCount(Long folderId) {
        LambdaUpdateWrapper<FavoriteFolder> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(FavoriteFolder::getId, folderId);
        updateWrapper.setSql("article_count = GREATEST(0, article_count - 1)");
        favoriteFolderService.update(updateWrapper);
    }

    private long toLong(Object val) {
        if (val == null) {
            return 0L;
        }
        if (val instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(val.toString());
        } catch (Exception ignore) {
            return 0L;
        }
    }
}
