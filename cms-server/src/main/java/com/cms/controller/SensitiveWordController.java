package com.cms.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.dto.SensitiveWordSaveDTO;
import com.cms.entity.CmsSensitiveWord;
import com.cms.service.SensitiveWordService;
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

/** 敏感词后台管理接口：增删改、启停、分页查询与热刷新 */
@RestController
@RequestMapping("/sensitive-words")
public class SensitiveWordController {

    @Autowired
    private SensitiveWordService sensitiveWordService;

    @GetMapping
    @RequirePerm("cms:sensitive:list")
    public Result<IPage<CmsSensitiveWord>> page(@RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "10") int size,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) Integer status) {
        return Result.ok(sensitiveWordService.page(page, size, keyword, status));
    }

    @PostMapping
    @RequirePerm("cms:sensitive:write")
    @OpLog(module = "SENSITIVE", action = "新增敏感词")
    public Result<Long> create(@RequestBody @Valid SensitiveWordSaveDTO dto) {
        return Result.ok("敏感词新增成功", sensitiveWordService.create(dto));
    }

    @PutMapping("/{id}")
    @RequirePerm("cms:sensitive:write")
    @OpLog(module = "SENSITIVE", action = "修改敏感词")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid SensitiveWordSaveDTO dto) {
        sensitiveWordService.update(id, dto);
        return Result.ok("敏感词修改成功", null);
    }

    @DeleteMapping("/{id}")
    @RequirePerm("cms:sensitive:write")
    @OpLog(module = "SENSITIVE", action = "删除敏感词")
    public Result<Void> delete(@PathVariable Long id) {
        sensitiveWordService.delete(id);
        return Result.ok("敏感词已删除", null);
    }

    @PutMapping("/{id}/status")
    @RequirePerm("cms:sensitive:write")
    @OpLog(module = "SENSITIVE", action = "启停敏感词")
    public Result<Void> status(@PathVariable Long id, @RequestParam Integer status) {
        sensitiveWordService.updateStatus(id, status);
        return Result.ok(status == 1 ? "敏感词已启用" : "敏感词已停用", null);
    }

    /** 手动热刷新（管理端改库后无需重启应用） */
    @PostMapping("/reload")
    @RequirePerm("cms:sensitive:write")
    @OpLog(module = "SENSITIVE", action = "热刷新敏感词库")
    public Result<Integer> reload() {
        return Result.ok("敏感词库已刷新", sensitiveWordService.reload());
    }
}
