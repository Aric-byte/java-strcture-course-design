package com.cms;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.ArticleStatus;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.service.ArticleService;
import com.cms.vo.ArticleVO;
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
import java.util.Arrays;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** CMS v0.3 文章管理、LEFT JOIN 分页检索与状态审核流单元测试 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class ArticleServiceTest {

    @Autowired
    private ArticleService articleService;

    @Autowired
    private DataSource dataSource;

    @Before
    public void setUpUser() {
        LoginUserVO editor = new LoginUserVO();
        editor.setId(2L);
        editor.setUsername("editor1");
        SecurityContext.set(editor);
    }

    @After
    public void cleanUp() {
        SecurityContext.clear();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM cms_article WHERE title LIKE 'UT_%'");
    }

    @Test
    public void pageQueryShouldJoinCategoryAndAuthor() {
        // v1.1 起编辑角色只能检索自己名下的文章（行级数据权限），
        // 本用例断言的是「全站分页 + LEFT JOIN 回填」，因此临时切到管理员身份，
        // 否则种子数据里别人的文章会被过滤掉，断言与业务语义就不再对应了。
        LoginUserVO admin = new LoginUserVO();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRoles(new HashSet<>(Arrays.asList("ADMIN")));
        SecurityContext.set(admin);
        try {
            ArticleQueryDTO q = new ArticleQueryDTO();
            q.setOrderBy("viewCount_desc");
            IPage<ArticleVO> page = articleService.pageQuery(1, 5, q);
            assertTrue("至少应查到 3 篇种子文章", page.getTotal() >= 3);
            ArticleVO first = page.getRecords().get(0);
            assertNotNull("应由 LEFT JOIN 回填分类名", first.getCategoryName());
            assertNotNull("应由 LEFT JOIN 回填作者名", first.getAuthorName());
        } finally {
            LoginUserVO editor = new LoginUserVO();
            editor.setId(2L);
            editor.setUsername("editor1");
            SecurityContext.set(editor);
        }
    }

    @Test
    public void illegalOrderByShouldBeRejected() {
        ArticleQueryDTO q = new ArticleQueryDTO();
        q.setOrderBy("id;DROP TABLE cms_article");
        try {
            articleService.pageQuery(1, 5, q);
            fail("非法排序字段应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void fullArticleAuditWorkflowShouldSucceed() {
        // 1. 编辑创建草稿
        ArticleSaveDTO save = new ArticleSaveDTO();
        save.setTitle("UT_审核流测试文章");
        save.setSummary("摘要");
        save.setContent("<p>正文内容</p>");
        save.setCategoryId(3L);
        Long id = articleService.create(save);

        ArticleVO detail = articleService.getDetail(id);
        assertEquals(Integer.valueOf(ArticleStatus.DRAFT), detail.getStatus());

        // 2. 提交审核 -> PENDING
        articleService.submitAudit(id);
        assertEquals(Integer.valueOf(ArticleStatus.PENDING), articleService.getDetail(id).getStatus());

        // 3. 切换审核员，驳回但未填原因应拒绝
        LoginUserVO auditor = new LoginUserVO();
        auditor.setId(3L);
        auditor.setUsername("auditor1");
        SecurityContext.set(auditor);

        ArticleAuditDTO badReject = new ArticleAuditDTO();
        badReject.setApproved(false);
        try {
            articleService.audit(id, badReject);
            fail("驳回不填原因应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }

        // 4. 填写驳回原因 -> REJECTED
        ArticleAuditDTO reject = new ArticleAuditDTO();
        reject.setApproved(false);
        reject.setRemark("缺少代码示例");
        articleService.audit(id, reject);
        ArticleVO rejected = articleService.getDetail(id);
        assertEquals(Integer.valueOf(ArticleStatus.REJECTED), rejected.getStatus());
        assertEquals("缺少代码示例", rejected.getAuditRemark());

        // 5. 编辑修改并重新提交 -> PENDING -> 审核通过 -> PUBLISHED
        save.setContent("<p>补充代码示例后的正文</p>");
        articleService.update(id, save);
        articleService.submitAudit(id);

        ArticleAuditDTO approve = new ArticleAuditDTO();
        approve.setApproved(true);
        approve.setRemark("内容完整，同意发布");
        articleService.audit(id, approve);

        ArticleVO published = articleService.getDetail(id);
        assertEquals(Integer.valueOf(ArticleStatus.PUBLISHED), published.getStatus());
        assertNotNull("审核通过应写入发布时间", published.getPublishTime());
        assertEquals(Long.valueOf(3L), published.getAuditorId());

        // 6. 已发布文章不允许直接修改
        try {
            articleService.update(id, save);
            fail("已发布文章直接修改应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }

        // 7. 下架 -> OFFLINE，再逻辑删除
        articleService.offline(id);
        assertEquals(Integer.valueOf(ArticleStatus.OFFLINE), articleService.getDetail(id).getStatus());

        articleService.delete(id);
        try {
            articleService.getDetail(id);
            fail("逻辑删除后详情查询应抛 404");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(404), e.getCode());
        }
    }
}
