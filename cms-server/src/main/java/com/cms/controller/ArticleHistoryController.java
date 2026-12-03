package com.cms.controller;

import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.entity.CmsArticleHistory;
import com.cms.service.ArticleHistoryService;
import com.cms.vo.ArticleHistoryVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 文章历史版本查询与一键回滚接口 */
@RestController
@RequestMapping("/articles/{id}")
public class ArticleHistoryController {

    @Autowired
    private ArticleHistoryService articleHistoryService;

    /** 历史版本列表（不返回正文大字段） */
    @GetMapping("/history")
    @RequirePerm("cms:article:list")
    public Result<List<ArticleHistoryVO>> history(@PathVariable Long id) {
        return Result.ok(articleHistoryService.listByArticle(id));
    }

    /** 某个历史版本的完整快照 */
    @GetMapping("/history/{historyId}")
    @RequirePerm("cms:article:list")
    public Result<CmsArticleHistory> historyDetail(@PathVariable Long id,
                                                   @PathVariable Long historyId) {
        return Result.ok(articleHistoryService.detail(id, historyId));
    }

    /** 回滚：回滚前会先保存当前版本，防止误操作丢失 */
    @PostMapping("/rollback/{historyId}")
    @RequirePerm("cms:article:write")
    @OpLog(module = "ARTICLE", action = "回滚文章历史版本")
    public Result<Void> rollback(@PathVariable Long id, @PathVariable Long historyId) {
        articleHistoryService.rollback(id, historyId);
        return Result.ok("已回滚到指定历史版本", null);
    }
}
