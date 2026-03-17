package com.yang.code.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yang.code.domain.entity.Category;

import java.util.List;
import java.util.Map;

public interface CategoryService extends IService<Category> {
    List<Category> listAll();

    void create(Category category);

    void update(Category category);

    void delete(Long id);

    /**
     * 根据分类id 去查询对应的name 返回一个map<long,string>/map<long,Category>
     */
    Map<Long, String> getCategoryNamesByIds(List<Long> categoryIds);

    String getCategoryNameById(Long categoryId);

    /**
     * 文章的分类信息一般不变动 存入redis 设置较长的过期时间
     * 更新分类呢？新增/删除/改名字之类的？？ 更新了数据库之后把redis中对应的数据删除即可
     * 下次再查询的时候 就得从数据库里面重新加载 就能看到新的了
     */
    void loadCategoryInfo2Redis();
}
