package com.cms.controller;

import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.dto.CategorySaveDTO;
import com.cms.dto.UserStatusDTO;
import com.cms.service.CategoryService;
import com.cms.vo.CategoryTreeVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 多级内容分类管理接口 */
@RestController
@RequestMapping("/categories")
public class CategoryController {

    @Autowired
    private CategoryService categoryService;

    @GetMapping("/tree")
    @RequirePerm("cms:category:list")
    public Result<List<CategoryTreeVO>> tree(@RequestParam(required = false) Integer status) {
        return Result.ok(categoryService.listTree(status));
    }

    @PostMapping
    @RequirePerm("cms:category:manage")
    @OpLog(module = "CATEGORY", action = "新增分类")
    public Result<Long> create(@RequestBody @Valid CategorySaveDTO dto) {
        return Result.ok("分类创建成功", categoryService.create(dto));
    }

    @PutMapping("/{id}")
    @RequirePerm("cms:category:manage")
    @OpLog(module = "CATEGORY", action = "修改分类")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid CategorySaveDTO dto) {
        categoryService.update(id, dto);
        return Result.ok("分类修改成功", null);
    }

    @PutMapping("/{id}/status")
    @RequirePerm("cms:category:manage")
    @OpLog(module = "CATEGORY", action = "启停分类")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody @Valid UserStatusDTO dto) {
        categoryService.updateStatus(id, dto.getStatus());
        return Result.ok("分类状态已更新", null);
    }

    @DeleteMapping("/{id}")
    @RequirePerm("cms:category:manage")
    @OpLog(module = "CATEGORY", action = "删除分类")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok("分类已删除", null);
    }
}
