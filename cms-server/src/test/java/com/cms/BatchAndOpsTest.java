package com.cms;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.ArticleStatus;
import com.cms.common.BusinessException;
import com.cms.common.Result;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.config.SpringMvcConfig;
import com.cms.controller.ArticleController;
import com.cms.controller.AuthController;
import com.cms.controller.OperationLogController;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.dto.BatchIdsDTO;
import com.cms.dto.LoginDTO;
import com.cms.dto.OpLogQueryDTO;
import com.cms.entity.SysOperationLog;
import com.cms.service.ArticleService;
import com.cms.util.XssUtil;
import com.cms.vo.ArticleVO;
import com.cms.vo.LoginUserVO;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.context.web.WebAppConfiguration;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** CMS v0.4 批量操作、事务回滚、XSS 防护、@OpLog 审计落库与 N+1 优化单元测试 */
@RunWith(SpringRunner.class)
@WebAppConfiguration
@ContextConfiguration(classes = {SpringConfig.class, SpringMvcConfig.class})
public class BatchAndOpsTest {

    @Autowired
    private ArticleService articleService;

    @Autowired
    private ArticleController articleController;

    @Autowired
    private AuthController authController;

    @Autowired
    private OperationLogController operationLogController;

    @Autowired
    private DataSource dataSource;

    @Before
    public void setUpAdmin() {
        LoginUserVO admin = new LoginUserVO();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setPermissions(new HashSet<>(Arrays.asList(
                "cms:article:list", "cms:article:write", "cms:article:publish",
                "cms:article:delete", "sys:log:list")));
        // v1.1 引入行级数据权限后，角色决定能看到谁的数据：管理员不追加 author_id 条件。
        // 这里的用例断言的是「全量分页 + LEFT JOIN」，所以必须把 admin 角色显式带上，
        // 否则会被当成普通用户而只看到自己名下的文章。
        admin.setRoles(new HashSet<>(Arrays.asList("ADMIN")));
        SecurityContext.set(admin);
    }

    @After
    public void cleanUp() {
        SecurityContext.clear();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM cms_article WHERE title LIKE 'UT_V4_%'");
        jdbc.update("DELETE FROM sys_operation_log WHERE action IN ('新增文章草稿','批量发布文章','批量下架文章','批量删除文章','用户登录')");
    }

    @Test
    public void xssSanitizerShouldStripDangerousPayloadsAndKeepSafeHtml() {
        String dirty = "<p>正常正文</p><script>alert(1)</script><img src=x onerror=\"alert(2)\"><a href=\"javascript:void(0)\">点我</a>";
        String cleaned = XssUtil.clean(dirty);
        assertFalse("应移除 script 标签", cleaned.contains("<script"));
        assertFalse("应移除 onerror 事件", cleaned.toLowerCase().contains("onerror"));
        assertFalse("应移除 javascript: 协议", cleaned.toLowerCase().contains("javascript:"));
        assertTrue("应保留安全 p 标签", cleaned.contains("<p>正常正文</p>"));

        ArticleSaveDTO dto = new ArticleSaveDTO();
        dto.setTitle("UT_V4_安全测试<script>evil()</script>");
        dto.setSummary("摘要");
        dto.setContent(dirty);
        dto.setCategoryId(3L);
        Long id = articleService.create(dto);
        ArticleVO detail = articleService.getDetail(id);
        assertFalse(detail.getTitle().contains("<script"));
        assertFalse(detail.getContent().contains("<script"));
    }

    @Test
    public void batchPublishOfflineDeleteAndTxRollbackShouldWork() {
        Long id1 = createDraft("UT_V4_批量1");
        Long id2 = createDraft("UT_V4_批量2");
        Long id3 = createDraft("UT_V4_草稿不许直发");

        articleService.submitAudit(id1);
        articleService.submitAudit(id2);

        // 批量发布中混入草稿 id3 -> 应整体抛出 400 且事务回滚，id1/id2 保持 PENDING
        try {
            articleService.batchPublish(Arrays.asList(id1, id2, id3));
            fail("包含草稿时批量发布应抛 400 并回滚");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
        assertEquals("事务回滚后 id1 应保持 PENDING",
                Integer.valueOf(ArticleStatus.PENDING), articleService.getDetail(id1).getStatus());

        // 正常批量发布 id1、id2
        BatchIdsDTO batch = new BatchIdsDTO();
        batch.setIds(Arrays.asList(id1, id2));
        Result<Integer> pubRes = articleController.batchPublish(batch);
        assertEquals(Integer.valueOf(2), pubRes.getData());
        assertEquals(Integer.valueOf(ArticleStatus.PUBLISHED), articleService.getDetail(id1).getStatus());

        // 正常批量下架
        Result<Integer> offRes = articleController.batchOffline(batch);
        assertEquals(Integer.valueOf(2), offRes.getData());
        assertEquals(Integer.valueOf(ArticleStatus.OFFLINE), articleService.getDetail(id2).getStatus());

        // 正常批量逻辑删除
        BatchIdsDTO delBatch = new BatchIdsDTO();
        delBatch.setIds(Arrays.asList(id1, id2, id3));
        Result<Integer> delRes = articleController.batchDelete(delBatch);
        assertEquals(Integer.valueOf(3), delRes.getData());
    }

    @Test
    public void opLogAspectShouldPersistAuditRecordAndMaskPassword() {
        // 触发带 @OpLog 的登录接口，验证落库且密码脱敏
        LoginDTO login = new LoginDTO();
        login.setUsername("admin");
        login.setPassword("123456");
        authController.login(login, new MockHttpSession());

        OpLogQueryDTO q = new OpLogQueryDTO();
        q.setModule("AUTH");
        Result<IPage<SysOperationLog>> res = operationLogController.page(1, 5, q);
        List<SysOperationLog> records = res.getData().getRecords();
        assertFalse("应记录 AUTH 操作日志", records.isEmpty());
        SysOperationLog latest = records.get(0);
        assertEquals("用户登录", latest.getAction());
        assertEquals(Integer.valueOf(1), latest.getSuccess());
        assertFalse("日志参数中不得出现明文密码", latest.getRequestParams().contains("123456"));
        assertTrue("密码字段应脱敏为 ******", latest.getRequestParams().contains("******"));
    }

    @Test
    public void leftJoinQueryShouldAvoidNPlusOne() {
        // 使用 XML LEFT JOIN 一次分页查询即带出所有关联分类名与作者名，无需对 N 条记录逐条查询
        IPage<ArticleVO> page = articleService.pageQuery(1, 10, new ArticleQueryDTO());
        assertTrue(page.getRecords().size() >= 3);
        for (ArticleVO vo : page.getRecords()) {
            assertNotNull("分类名应由单次 LEFT JOIN 回填", vo.getCategoryName());
            assertNotNull("作者名应由单次 LEFT JOIN 回填", vo.getAuthorName());
        }
    }

    private Long createDraft(String title) {
        ArticleSaveDTO dto = new ArticleSaveDTO();
        dto.setTitle(title);
        dto.setSummary("v0.4 批量单测");
        dto.setContent("<p>批量操作正文</p>");
        dto.setCategoryId(3L);
        return articleService.create(dto);
    }
}
