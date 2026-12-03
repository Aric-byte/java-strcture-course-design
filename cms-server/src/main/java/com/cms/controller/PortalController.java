package com.cms.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.ArticleStatus;
import com.cms.common.BusinessException;
import com.cms.common.Result;
import com.cms.dto.ArticleQueryDTO;
import com.cms.entity.CmsTag;
import com.cms.mapper.StatsMapper;
import com.cms.service.ArticleService;
import com.cms.service.CategoryService;
import com.cms.service.TagService;
import com.cms.vo.ArticleVO;
import com.cms.vo.CategoryTreeVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 公开只读门户接口（仅展示已发布内容，无需登录） */
@RestController
@RequestMapping("/portal")
public class PortalController {

    @Autowired
    private ArticleService articleService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private TagService tagService;

    @Autowired
    private StatsMapper statsMapper;

    @GetMapping("/categories")
    public Result<List<CategoryTreeVO>> categories() {
        return Result.ok(categoryService.listTree(1));
    }

    @GetMapping("/articles")
    public Result<IPage<ArticleVO>> articles(@RequestParam(name = "page", defaultValue = "1") int page,
                                             @RequestParam(name = "size", defaultValue = "10") int size,
                                             @RequestParam(name = "categoryId", required = false) Long categoryId,
                                             @RequestParam(name = "keyword", required = false) String keyword,
                                             @RequestParam(name = "orderBy", required = false) String orderBy) {
        ArticleQueryDTO q = new ArticleQueryDTO();
        q.setStatus(ArticleStatus.PUBLISHED);
        q.setCategoryId(categoryId);
        q.setKeyword(keyword);
        q.setOrderBy(orderBy != null ? orderBy : "publishTime_desc");
        return Result.ok(articleService.pageQuery(page, size, q));
    }

    @GetMapping("/articles/{id}")
    public Result<Map<String, Object>> detail(@PathVariable("id") Long id) {
        ArticleVO detail = articleService.getDetail(id);
        if (!Integer.valueOf(ArticleStatus.PUBLISHED).equals(detail.getStatus())) {
            throw new BusinessException(404, "文章未发布或不存在");
        }
        statsMapper.incrementArticleViewCount(id);
        detail.setViewCount((detail.getViewCount() == null ? 0 : detail.getViewCount()) + 1);
        List<CmsTag> tags = tagService.getArticleTags(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("article", detail);
        data.put("tags", tags);
        return Result.ok(data);
    }
}
