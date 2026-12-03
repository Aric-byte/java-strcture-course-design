package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.ArticleStatus;
import com.cms.common.AuditActions;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.entity.CmsArticle;
import com.cms.entity.CmsAuditRecord;
import com.cms.mapper.CmsArticleMapper;
import com.cms.vo.ArticleVO;
import com.cms.vo.LoginUserVO;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 两级审核流转的集成测试。
 *
 * <p>测的是真实链路：Service → MyBatis XML（CAS UPDATE）→ MySQL，
 * 因此需要本机 ssm_cms 库已按 sql/init.sql 与 sql/migrations 初始化。</p>
 *
 * <p>为什么不 mock Mapper：这次改动的风险点正是「SQL 里 WHERE 有没有带前置状态」，
 * mock 掉 Mapper 就把最该验证的东西测没了。</p>
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class AuditFlowTest {

    private static final long AUTHOR_ID = 2L;    // editor1
    private static final long AUDITOR_ID = 3L;   // auditor1

    @Autowired
    private ArticleService articleService;

    @Autowired
    private CmsArticleMapper articleMapper;

    private Long articleId;

    @Before
    public void setUp() {
        login(AUTHOR_ID, "editor1", "EDITOR");
        articleId = createDraftArticle();
    }

    @After
    public void tearDown() {
        SecurityContext.clear();
    }

    @Test
    public void 完整两级流转_提交_初审通过_终审通过_最终发布() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");

        articleService.submitAudit(articleId);
        assertEquals(Integer.valueOf(ArticleStatus.PENDING), statusOf(articleId));

        int afterFirst = articleService.firstAudit(articleId, audit(true, "结构完整，转终审"));
        assertEquals(ArticleStatus.FINAL_PENDING, afterFirst);
        // 初审通过不等于发布：不能写发布时间
        assertNull(articleMapper.selectById(articleId).getPublishTime());

        int afterFinal = articleService.finalAudit(articleId, audit(true, "同意发布"));
        assertEquals(ArticleStatus.PUBLISHED, afterFinal);
        assertNotNull(articleMapper.selectById(articleId).getPublishTime());

        List<CmsAuditRecord> records = articleService.listAuditRecords(articleId);
        assertEquals(3, records.size());
        // 倒序：最新的在最前
        assertEquals(AuditActions.FINAL_PASS, records.get(0).getAction());
        assertEquals(AuditActions.FIRST_PASS, records.get(1).getAction());
        assertEquals(AuditActions.SUBMIT, records.get(2).getAction());
        assertEquals("auditor1", records.get(0).getAuditorName());
        assertEquals(Integer.valueOf(ArticleStatus.FINAL_PENDING), records.get(0).getFromStatus());
        assertEquals(Integer.valueOf(ArticleStatus.PUBLISHED), records.get(0).getToStatus());
    }

    @Test
    public void 初审驳回_未填原因_返回400且状态不变() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");
        articleService.submitAudit(articleId);

        try {
            articleService.firstAudit(articleId, audit(false, null));
            fail("驳回未填原因应当抛业务异常");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
            assertTrue(e.getMessage().contains("驳回原因"));
        }
        assertEquals(Integer.valueOf(ArticleStatus.PENDING), statusOf(articleId));
        // 失败不应留下流转记录
        assertTrue(articleService.listAuditRecords(articleId).size() == 1);
    }

    @Test
    public void 初审驳回_填了原因_进入已驳回并可重新提交() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");
        articleService.submitAudit(articleId);

        int afterReject = articleService.firstAudit(articleId, audit(false, "标题太笼统，请补充信息量"));
        assertEquals(ArticleStatus.REJECTED, afterReject);
        assertEquals("标题太笼统，请补充信息量", articleMapper.selectById(articleId).getAuditRemark());

        login(AUTHOR_ID, "editor1", "EDITOR");
        articleService.submitAudit(articleId);
        assertEquals(Integer.valueOf(ArticleStatus.PENDING), statusOf(articleId));
        // 重新提交时清掉上一轮驳回意见，避免作者看到过期意见
        assertEquals("", articleMapper.selectById(articleId).getAuditRemark());
    }

    @Test
    public void 终审_在非待终审状态_返回400() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");
        articleService.submitAudit(articleId);

        try {
            articleService.finalAudit(articleId, audit(true, "跳级终审"));
            fail("跳过初审直接终审应当被拒绝");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
            assertTrue(e.getMessage().contains("初审通过"));
        }
        assertEquals(Integer.valueOf(ArticleStatus.PENDING), statusOf(articleId));
    }

    @Test
    public void CAS_状态已变更时更新影响行数为0() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");
        articleService.submitAudit(articleId);
        articleService.firstAudit(articleId, audit(true, "初审通过"));

        // 此时状态已是 FINAL_PENDING(5)，再拿旧前置状态 PENDING(1) 去更新必须一条也改不动
        int affected = articleMapper.updateStatusWithCas(articleId, ArticleStatus.PENDING,
                ArticleStatus.FINAL_PENDING, AUDITOR_ID, "重复提交", null);
        assertEquals(0, affected);
        assertEquals(Integer.valueOf(ArticleStatus.FINAL_PENDING), statusOf(articleId));
    }

    @Test
    public void 旧版一级审核接口保持可用_审核通过直接发布() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");
        articleService.submitAudit(articleId);

        articleService.audit(articleId, audit(true, null));
        assertEquals(Integer.valueOf(ArticleStatus.PUBLISHED), statusOf(articleId));
        assertNotNull(articleMapper.selectById(articleId).getPublishTime());

        List<CmsAuditRecord> records = articleService.listAuditRecords(articleId);
        assertEquals(AuditActions.AUDIT_PASS, records.get(0).getAction());
    }

    @Test
    public void 详情接口能看到新状态与新备注() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");
        articleService.submitAudit(articleId);
        articleService.firstAudit(articleId, audit(false, "内容与标题不符"));

        IPage<ArticleVO> page = articleService.pageQuery(1, 10, new ArticleQueryDTO());
        ArticleVO hit = page.getRecords().stream()
                .filter(v -> articleId.equals(v.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("分页结果里应能查到刚被驳回的文章"));
        assertEquals(Integer.valueOf(ArticleStatus.REJECTED), hit.getStatus());
        assertEquals("内容与标题不符", hit.getAuditRemark());
        // ArticleVO.auditorName 取自 sys_user.nickname（LEFT JOIN），不是登录名
        assertNotNull(hit.getAuditorName());
    }

    // ------------------------------------------------------------------
    // 工具方法
    // ------------------------------------------------------------------

    private Long createDraftArticle() {
        CmsArticle article = new CmsArticle();
        article.setTitle("单测-审核流-" + System.nanoTime());
        article.setSummary("集成测试用草稿");
        article.setContent("<p>集成测试正文</p>");
        article.setCategoryId(3L);
        article.setAuthorId(AUTHOR_ID);
        article.setStatus(ArticleStatus.DRAFT);
        article.setViewCount(0);
        articleMapper.insert(article);
        return article.getId();
    }

    private Integer statusOf(Long id) {
        return articleMapper.selectById(id).getStatus();
    }

    private ArticleAuditDTO audit(boolean approved, String remark) {
        ArticleAuditDTO dto = new ArticleAuditDTO();
        dto.setApproved(approved);
        dto.setRemark(remark);
        return dto;
    }

    private void login(Long id, String username, String... roles) {
        LoginUserVO user = new LoginUserVO();
        user.setId(id);
        user.setUsername(username);
        user.setNickname(username);
        user.setRoles(new HashSet<>(Arrays.asList(roles)));
        SecurityContext.set(user);
    }
}
