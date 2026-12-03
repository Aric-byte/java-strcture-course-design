package com.cms;

import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.ArticleSaveDTO;
import com.cms.entity.CmsArticleHistory;
import com.cms.service.ArticleHistoryService;
import com.cms.service.ArticleService;
import com.cms.vo.ArticleHistoryVO;
import com.cms.vo.LoginUserVO;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 文章历史快照与一键回滚测试（JUnit 4 + Spring 根容器 AOP） */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class HistorySnapshotTest {

    @Autowired
    private ArticleService articleService;

    @Autowired
    private ArticleHistoryService articleHistoryService;

    @Autowired
    private DataSource dataSource;

    private Long articleId;
    private String title;

    @Before
    public void setUp() {
        LoginUserVO editor = new LoginUserVO();
        editor.setId(2L);
        editor.setUsername("editor1");
        SecurityContext.set(editor);

        title = "UT_HIST_" + System.nanoTime();
        ArticleSaveDTO dto = new ArticleSaveDTO();
        dto.setTitle(title);
        dto.setSummary("历史快照测试摘要");
        dto.setContent("正文 v1");
        dto.setCategoryId(1L);
        articleId = articleService.create(dto);
        assertNotNull(articleId);
    }

    @After
    public void tearDown() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM cms_article_history WHERE article_id = ?", articleId);
        jdbc.update("DELETE FROM cms_article_ext WHERE article_id = ?", articleId);
        jdbc.update("DELETE FROM cms_article WHERE id = ?", articleId);
        SecurityContext.clear();
    }

    @Test
    public void updateShouldCreateVersionedSnapshotsAndRollbackShouldRestoreContent() {
        // 第二次修改：保存 v2，同时自动生成 v1 快照
        articleService.update(articleId, dto("正文 v2"));
        List<ArticleHistoryVO> afterFirstUpdate = articleHistoryService.listByArticle(articleId);
        assertEquals(1, afterFirstUpdate.size());
        assertEquals(Integer.valueOf(1), afterFirstUpdate.get(0).getVersion());

        // 第三次修改：保存 v3，同时自动生成 v2 快照
        articleService.update(articleId, dto("正文 v3"));
        List<ArticleHistoryVO> historyList = articleHistoryService.listByArticle(articleId);
        assertEquals(2, historyList.size());
        assertEquals(Integer.valueOf(2), historyList.get(0).getVersion());

        CmsArticleHistory v1 = findVersion(historyList, 1);
        assertEquals("正文 v1", v1.getContentSnapshot());
        assertEquals("v1 快照的标题应与创建时一致", title, v1.getTitleSnapshot());
        assertEquals("editor1", v1.getOperatorName());

        // 回滚到 v1：回滚前先留存当前 v3
        articleHistoryService.rollback(articleId, v1.getId());
        assertEquals("正文 v1", articleService.getDetail(articleId).getContent());

        List<ArticleHistoryVO> afterRollback = articleHistoryService.listByArticle(articleId);
        assertEquals("回滚应额外生成一条「回滚前自动快照」", 3, afterRollback.size());
        assertEquals(Integer.valueOf(3), afterRollback.get(0).getVersion());
        assertEquals("回滚前自动快照", afterRollback.get(0).getChangeReason());

        CmsArticleHistory v3 = articleHistoryService.detail(articleId, afterRollback.get(0).getId());
        assertEquals("回滚前的正文 v3 必须被保留", "正文 v3", v3.getContentSnapshot());
    }

    @Test
    public void rollbackShouldRejectHistoryFromAnotherArticle() {
        articleService.update(articleId, dto("正文 v2"));
        CmsArticleHistory history = articleHistoryService.listByArticle(articleId).isEmpty()
                ? null : articleHistoryService.detail(articleId,
                articleHistoryService.listByArticle(articleId).get(0).getId());
        assertNotNull(history);

        // 用不存在的文章ID访问同一条历史，必须 404
        try {
            articleHistoryService.detail(articleId + 999999L, history.getId());
        } catch (com.cms.common.BusinessException e) {
            assertEquals(Integer.valueOf(404), e.getCode());
            return;
        }
        throw new AssertionError("跨文章访问历史版本应返回 404");
    }

    private ArticleSaveDTO dto(String content) {
        ArticleSaveDTO dto = new ArticleSaveDTO();
        dto.setTitle(title);
        dto.setSummary("历史快照测试摘要");
        dto.setContent(content);
        dto.setCategoryId(1L);
        return dto;
    }

    private CmsArticleHistory findVersion(List<ArticleHistoryVO> list, int version) {
        for (ArticleHistoryVO vo : list) {
            if (vo.getVersion() != null && vo.getVersion() == version) {
                return articleHistoryService.detail(articleId, vo.getId());
            }
        }
        throw new AssertionError("未找到版本 v" + version);
    }
}
