package com.cms;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.mapper.CmsCategoryMapper;
import com.cms.mapper.SysUserMapper;
import com.cms.service.ArticleService;
import com.cms.vo.ArticleVO;
import com.cms.vo.LoginUserVO;
import org.apache.log4j.AppenderSkeleton;
import org.apache.log4j.Logger;
import org.apache.log4j.spi.LoggingEvent;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 垂直拆表验证：列表只查轻量字段、详情通过 LEFT JOIN 扩展表回填正文。
 *
 * <p>输出列表/详情的耗时对比日志，供结题报告「SQL 专项优化」章节引用。
 * 真正避免 N+1 的关键是列表一次 LEFT JOIN 分类/作者，不查 content 大字段。</p>
 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class VerticalSplitTest {

    private static final Logger log = Logger.getLogger(VerticalSplitTest.class);

    @Autowired
    private ArticleService articleService;

    @Autowired
    private CmsCategoryMapper categoryMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private DataSource dataSource;

    private final List<Long> createdIds = new ArrayList<>();
    private String bigContent;

    @Before
    public void setUp() {
        LoginUserVO admin = new LoginUserVO();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRoles(new HashSet<>(Arrays.asList("ADMIN")));
        SecurityContext.set(admin);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 400; i++) {
            sb.append("<p>大字段正文段落 ").append(i).append("：用于验证列表不扫描 content。</p>");
        }
        bigContent = sb.toString();

        for (int i = 0; i < 5; i++) {
            ArticleSaveDTO dto = new ArticleSaveDTO();
            dto.setTitle("UT_SPLIT_" + System.nanoTime() + "_" + i);
            dto.setSummary("垂直拆表测试摘要 " + i);
            dto.setContent(bigContent + i);
            dto.setCategoryId(1L);
            createdIds.add(articleService.create(dto));
        }
    }

    @After
    public void tearDown() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        for (Long id : createdIds) {
            jdbc.update("DELETE FROM cms_article_history WHERE article_id = ?", id);
            jdbc.update("DELETE FROM cms_article_ext WHERE article_id = ?", id);
            jdbc.update("DELETE FROM cms_article WHERE id = ?", id);
        }
        SecurityContext.clear();
    }

    @Test
    public void listShouldNotSelectContentAndDetailShouldJoinExt() {
        ArticleQueryDTO query = new ArticleQueryDTO();
        query.setOrderBy("id_desc");

        Logger mapperLogger = Logger.getLogger("com.cms.mapper");
        CountingAppender counter = new CountingAppender();
        mapperLogger.addAppender(counter);
        int optimizedSqlCount;
        int beforeSqlCount;
        try {
            // 优化后：1 条 COUNT + 1 条 LEFT JOIN 分页
            counter.reset();
            long pageStart = System.nanoTime();
            IPage<ArticleVO> page = articleService.pageQuery(1, 20, query);
            long pageMs = (System.nanoTime() - pageStart) / 1_000_000;
            optimizedSqlCount = counter.getCount();
            assertTrue("至少应有 5 篇测试文章", page.getTotal() >= 5);

            // 模拟优化前：先分页查出 N 条，再循环查分类/作者（2N 次回表）
            counter.reset();
            IPage<ArticleVO> oldStylePage = articleService.pageQuery(1, 20, query);
            for (ArticleVO vo : oldStylePage.getRecords()) {
                categoryMapper.selectById(vo.getCategoryId());
                sysUserMapper.selectById(vo.getAuthorId());
            }
            beforeSqlCount = counter.getCount();

            assertTrue("优化后列表 SQL 应控制在 3 条以内，实际：" + optimizedSqlCount,
                    optimizedSqlCount <= 3);
            assertTrue("优化前循环回表应明显多于优化后，before=" + beforeSqlCount
                            + ", after=" + optimizedSqlCount,
                    beforeSqlCount > optimizedSqlCount + 4);

            for (ArticleVO vo : page.getRecords()) {
                // 列表 SQL 没有 select content，避免大字段进入内存
                assertNull("列表不应返回正文大字段", vo.getContent());
            }

            Long id = createdIds.get(0);
            long detailStart = System.nanoTime();
            ArticleVO detail = articleService.getDetail(id);
            long detailMs = (System.nanoTime() - detailStart) / 1_000_000;

            assertNotNull(detail);
            assertEquals("详情应通过 LEFT JOIN cms_article_ext 回填完整正文", bigContent + 0, detail.getContent());

            log.info("[垂直拆表] SQL 条数对比：优化前=" + beforeSqlCount + " 条（1 COUNT + 1 列表 + 2N 回表），优化后="
                    + optimizedSqlCount + " 条；列表耗时=" + pageMs + "ms，详情耗时=" + detailMs
                    + "ms（LEFT JOIN cms_article_ext 回填正文），测试文章数=" + createdIds.size());
        } finally {
            mapperLogger.removeAppender(counter);
        }
    }

    /** 只统计 MyBatis 的 Preparing 日志，用于对比优化前后的 SQL 条数 */
    private static class CountingAppender extends AppenderSkeleton {
        private int count;

        @Override
        protected void append(LoggingEvent event) {
            String message = event.getRenderedMessage();
            if (message != null && message.contains("Preparing:")) {
                count++;
            }
        }

        @Override
        public void close() {
        }

        @Override
        public boolean requiresLayout() {
            return false;
        }

        private void reset() {
            count = 0;
        }

        private int getCount() {
            return count;
        }
    }
}
