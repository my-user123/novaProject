package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.domain.entity.Category;
import com.yang.code.service.CategoryService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 分类 Controller
 * <p>
 * 分类数据属于"配置型数据"，几乎只读，全部接口公开（已在 SecurityConfig 添加白名单）。
 * 建议后续加 Redis 缓存：@Cacheable(value = "category:all")
 * </p>
 *
 * @author yang
 */
@RestController
@RequestMapping("/categories")
public class CategoryController {

    @Resource
    private CategoryService categoryService;

    /**
     * 获取所有分类（按 sort 降序，sort 越大越靠前）
     * GET /categories
     */
    @GetMapping
    public Result<List<Category>> listAll() {
        // 将分类信息加载到redis中
        categoryService.loadCategoryInfo2Redis();
        // 按 sort 字段降序查询，保证前端展示顺序与后台配置一致
        List<Category> list = categoryService.listAll();
        // sort 降序排序（ServiceImpl 里 selectList(null) 不带排序，在这里补充）
        list.sort((a, b) -> {
            int sa = a.getSort() == null ? 0 : a.getSort();
            int sb = b.getSort() == null ? 0 : b.getSort();
            return Integer.compare(sb, sa); // 降序
        });
        System.out.println(list);
        return Result.success(list);
    }
}
