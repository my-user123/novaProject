package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.Tag;

import java.util.List;

public interface TagService extends IService<Tag> {
    List<Tag> listAll();

    void create(Tag tag);

    void delete(Long id);

    /**
     * 根据tags的id去查询对应的name
     */
    List<String> listTagNameByIds(List<Long> tagsId);

    /**
     * 检查tag表是否已经有这个标签 没有的话 返回null 有的话 返回
     */
    Tag checkTagByName(String name);

    void addCount(Long id, int i);

    /**
     * 更新集合里面的tags的使用次数
     */
    void updateCountList(List<Long> tagsId, int i);

}
