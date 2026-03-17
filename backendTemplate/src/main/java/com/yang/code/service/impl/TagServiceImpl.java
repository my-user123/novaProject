package com.yang.code.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.domain.entity.Tag;
import com.yang.code.mapper.TagMapper;
import com.yang.code.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.List;

/**
 * 标签服务实现类
 *
 * @author yang
 */
@Service
@RequiredArgsConstructor
public class TagServiceImpl extends ServiceImpl<TagMapper, Tag> implements TagService {

    private final TagMapper tagMapper;

    @Override
    public List<Tag> listAll() {
        return tagMapper.selectList(null);
    }

    @Override
    public void create(Tag tag) {
        tagMapper.insert(tag);
    }

    @Override
    public void delete(Long id) {
        tagMapper.deleteById(id);
    }

    @Override
    public List<String> listTagNameByIds(List<Long> tagsId) {
        return tagMapper.selectBatchIds(tagsId).stream().map(Tag::getName).toList();
    }

    @Override
    public Tag checkTagByName(String name) {
        return tagMapper.selectOne(new LambdaQueryWrapper<Tag>().eq(name != null, Tag::getName, name));
    }

    @Override
    public void addCount(Long id, int i) {
        // 1. 创建 Wrapper 对象
        LambdaUpdateWrapper<Tag> updateWrapper = new LambdaUpdateWrapper<>();

        // 2. 设置过滤条件 (eq) 和 自增逻辑 (setIncrBy)
        updateWrapper.eq(Tag::getId, id) // 注意：条件是单独的方法调用
                .setIncrBy(Tag::getUseCount, i); // 将 use_count 增加 i

        // 3. 必须调用 mapper 的 update 方法才会真正执行 SQL
        tagMapper.update(null, updateWrapper);
    }

    @Override
    public void updateCountList(List<Long> tagsId, int i) {
        // 批量的进行更新
        // 1. 安全检查：如果列表为空，直接返回，避免执行无效 SQL 甚至报错
        if (CollectionUtils.isEmpty(tagsId)) {
            return;
        }
        // 2. 创建 Wrapper
        LambdaUpdateWrapper<Tag> updateWrapper = new LambdaUpdateWrapper<>();
        // 3. 使用 .in() 方法匹配多个 ID
        updateWrapper.in(Tag::getId, tagsId) // WHERE id IN (id1, id2, ...)
                .setIncrBy(Tag::getUseCount, i); // 每个匹配到的标签 use_count + i
        // 4. 执行更新
        tagMapper.update(null, updateWrapper);
    }
}
