package com.cms.controller;

import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.dto.ArticleTagBindDTO;
import com.cms.dto.TagSaveDTO;
import com.cms.entity.CmsTag;
import com.cms.service.TagService;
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
import java.util.Map;

/** 内容标签与文章多标签关联接口 */
@RestController
@RequestMapping("/tags")
public class TagController {

    @Autowired
    private TagService tagService;

    @GetMapping
    @RequirePerm("cms:article:list")
    public Result<List<CmsTag>> list(@RequestParam(name = "keyword", required = false) String keyword) {
        return Result.ok(tagService.listAll(keyword));
    }

    @PostMapping
    @RequirePerm("cms:article:write")
    @OpLog(module = "TAG", action = "新增内容标签")
    public Result<Map<String, Long>> create(@Valid @RequestBody TagSaveDTO dto) {
        return Result.ok("创建成功", Map.of("id", tagService.create(dto)));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("cms:article:delete")
    @OpLog(module = "TAG", action = "删除内容标签")
    public Result<Void> delete(@PathVariable("id") Long id) {
        tagService.delete(id);
        return Result.ok("删除成功", null);
    }

    @GetMapping("/article/{articleId}")
    @RequirePerm("cms:article:list")
    public Result<List<CmsTag>> articleTags(@PathVariable("articleId") Long articleId) {
        return Result.ok(tagService.getArticleTags(articleId));
    }

    @PutMapping("/article/{articleId}")
    @RequirePerm("cms:article:write")
    @OpLog(module = "TAG", action = "批量绑定文章标签")
    public Result<Void> bindArticleTags(@PathVariable("articleId") Long articleId,
                                        @RequestBody ArticleTagBindDTO dto) {
        tagService.bindArticleTags(articleId, dto == null ? null : dto.getTagIds());
        return Result.ok("标签绑定成功", null);
    }
}
