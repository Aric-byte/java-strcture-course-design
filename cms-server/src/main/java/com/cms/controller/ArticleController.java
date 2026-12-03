package com.cms.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.dto.BatchIdsDTO;
import com.cms.entity.CmsAuditRecord;
import com.cms.service.ArticleService;
import com.cms.vo.ArticleVO;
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

/** 文章管理与审核流 RESTful 接口 */
@RestController
@RequestMapping("/articles")
public class ArticleController {

    @Autowired
    private ArticleService articleService;

    @GetMapping
    @RequirePerm("cms:article:list")
    public Result<IPage<ArticleVO>> page(@RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "10") int size,
                                         ArticleQueryDTO query) {
        return Result.ok(articleService.pageQuery(page, size, query));
    }

    @GetMapping("/{id}")
    @RequirePerm("cms:article:list")
    public Result<ArticleVO> detail(@PathVariable Long id) {
        return Result.ok(articleService.getDetail(id));
    }

    @PostMapping
    @RequirePerm("cms:article:write")
    @OpLog(module = "ARTICLE", action = "新增文章草稿")
    public Result<Long> create(@RequestBody @Valid ArticleSaveDTO dto) {
        return Result.ok("文章草稿创建成功", articleService.create(dto));
    }

    @PutMapping("/{id}")
    @RequirePerm("cms:article:write")
    @OpLog(module = "ARTICLE", action = "修改文章内容")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid ArticleSaveDTO dto) {
        articleService.update(id, dto);
        return Result.ok("文章修改成功", null);
    }

    @PostMapping("/{id}/submit")
    @RequirePerm("cms:article:write")
    @OpLog(module = "ARTICLE", action = "提交文章审核")
    public Result<Void> submitAudit(@PathVariable Long id) {
        articleService.submitAudit(id);
        return Result.ok("已提交审核", null);
    }

    @PostMapping("/{id}/audit")
    @RequirePerm("cms:article:audit")
    @OpLog(module = "ARTICLE", action = "审核文章")
    public Result<Void> audit(@PathVariable Long id, @RequestBody @Valid ArticleAuditDTO dto) {
        articleService.audit(id, dto);
        return Result.ok(Boolean.TRUE.equals(dto.getApproved()) ? "审核通过并已发布" : "已驳回", null);
    }

    /**
     * 初审：待审核 → 初审通过·待终审 / 已驳回。
     *
     * <p>为什么不复用 {@link #audit}？因为 v1.0 的审核是一步到位直接发布，
     * 已经有前端调用方与回归用例依赖它的语义；两级流程用独立路径，彼此不打扰。</p>
     */
    @PostMapping("/{id}/first-audit")
    @RequirePerm("cms:article:first_audit")
    @OpLog(module = "ARTICLE", action = "文章初审")
    public Result<Integer> firstAudit(@PathVariable Long id, @RequestBody @Valid ArticleAuditDTO dto) {
        int status = articleService.firstAudit(id, dto);
        String msg = Boolean.TRUE.equals(dto.getApproved()) ? "初审通过，等待终审" : "初审驳回";
        return Result.ok(msg, status);
    }

    /** 终审：初审通过·待终审 → 已发布 / 已驳回 */
    @PostMapping("/{id}/final-audit")
    @RequirePerm("cms:article:final_audit")
    @OpLog(module = "ARTICLE", action = "文章终审")
    public Result<Integer> finalAudit(@PathVariable Long id, @RequestBody @Valid ArticleAuditDTO dto) {
        int status = articleService.finalAudit(id, dto);
        String msg = Boolean.TRUE.equals(dto.getApproved()) ? "终审通过，文章已发布" : "终审驳回";
        return Result.ok(msg, status);
    }

    /** 审核流转记录（谁、什么时候、从什么状态改到什么状态、意见） */
    @GetMapping("/{id}/audit-records")
    @RequirePerm("cms:article:list")
    public Result<List<CmsAuditRecord>> auditRecords(@PathVariable Long id) {
        return Result.ok(articleService.listAuditRecords(id));
    }

    @PostMapping("/{id}/offline")
    @RequirePerm("cms:article:publish")
    @OpLog(module = "ARTICLE", action = "下架文章")
    public Result<Void> offline(@PathVariable Long id) {
        articleService.offline(id);
        return Result.ok("文章已下架", null);
    }

    @DeleteMapping("/{id}")
    @RequirePerm("cms:article:delete")
    @OpLog(module = "ARTICLE", action = "删除文章")
    public Result<Void> delete(@PathVariable Long id) {
        articleService.delete(id);
        return Result.ok("文章已逻辑删除", null);
    }

    @PostMapping("/batch/publish")
    @RequirePerm("cms:article:publish")
    @OpLog(module = "ARTICLE", action = "批量发布文章")
    public Result<Integer> batchPublish(@RequestBody @Valid BatchIdsDTO dto) {
        int count = articleService.batchPublish(dto.getIds());
        return Result.ok("批量发布成功，共 " + count + " 篇", count);
    }

    @PostMapping("/batch/offline")
    @RequirePerm("cms:article:publish")
    @OpLog(module = "ARTICLE", action = "批量下架文章")
    public Result<Integer> batchOffline(@RequestBody @Valid BatchIdsDTO dto) {
        int count = articleService.batchOffline(dto.getIds());
        return Result.ok("批量下架成功，共 " + count + " 篇", count);
    }

    @DeleteMapping("/batch")
    @RequirePerm("cms:article:delete")
    @OpLog(module = "ARTICLE", action = "批量删除文章")
    public Result<Integer> batchDelete(@RequestBody @Valid BatchIdsDTO dto) {
        int count = articleService.batchDelete(dto.getIds());
        return Result.ok("批量删除成功，共 " + count + " 篇", count);
    }
}
