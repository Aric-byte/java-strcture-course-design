package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.ArticleStatus;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.ArticleQueryDTO;
import com.cms.entity.CmsArticle;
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
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 数据权限（行级）集成测试。
 *
 * <p>验证三件事：</p>
 * <ol>
 *   <li>编辑角色查列表时，SQL 被自动追加 author_id 条件，只能看到自己的文章；</li>
 *   <li>管理员与审核员不追加条件，能看到全量（审核要及时发现别人的稿子）；</li>
 *   <li>没有注解的 Mapper 方法不受影响（本测试用 selectById 间接覆盖：
 *       它能查到别人名下的文章，说明拦截器只作用于打了 {@code @DataScope} 的方法）。</li>
 * </ol>
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class DataScopeTest {

    private static final long ADMIN_ID = 1L;
    private static final long EDITOR_ID = 2L;
    private static final long AUDITOR_ID = 3L;

    @Autowired
    private ArticleService articleService;

    @Autowired
    private CmsArticleMapper articleMapper;

    private Long editorArticleId;
    private Long adminArticleId;

    @Before
    public void setUp() {
        editorArticleId = createArticle(EDITOR_ID, "单测-数据权限-编辑的文章");
        adminArticleId = createArticle(ADMIN_ID, "单测-数据权限-管理员的文章");
    }

    @After
    public void tearDown() {
        SecurityContext.clear();
    }

    @Test
    public void 编辑角色只能查到自己名下的文章() {
        login(EDITOR_ID, "editor1", "EDITOR");

        List<ArticleVO> records = queryAll();
        assertFalse("编辑角色不应该一条都查不到（说明过滤条件写错了）", records.isEmpty());
        assertEquals("编辑角色只能看到自己的文章",
                records.stream().allMatch(v -> EDITOR_ID == v.getAuthorId()), true);
        assertTrue("应包含自己刚创建的草稿",
                records.stream().anyMatch(v -> editorArticleId.equals(v.getId())));
        assertFalse("不应包含管理员的文章",
                records.stream().anyMatch(v -> adminArticleId.equals(v.getId())));
    }

    @Test
    public void 管理员能看到全量文章() {
        login(ADMIN_ID, "admin", "ADMIN");

        List<ArticleVO> records = queryAll();
        assertTrue("管理员应能看到编辑的文章",
                records.stream().anyMatch(v -> editorArticleId.equals(v.getId())));
        assertTrue("管理员应能看到自己的文章",
                records.stream().anyMatch(v -> adminArticleId.equals(v.getId())));
    }

    @Test
    public void 审核员能看到全量文章() {
        login(AUDITOR_ID, "auditor1", "AUDITOR");

        List<ArticleVO> records = queryAll();
        assertTrue("审核员要能审到编辑提交的稿子",
                records.stream().anyMatch(v -> editorArticleId.equals(v.getId())));
        assertTrue(records.stream().anyMatch(v -> adminArticleId.equals(v.getId())));
    }

    @Test
    public void 未知角色按最小权限处理_看不到别人的文章() {
        login(99L, "guest", "GUEST");

        List<ArticleVO> records = queryAll();
        assertEquals("未归类角色应被当作只读本人数据，结果为空",
                0, records.size());
    }

    @Test
    public void 没有数据权限注解的方法不受影响() {
        login(EDITOR_ID, "editor1", "EDITOR");

        // selectById 未标 @DataScope，因此能读到管理员名下的文章：
        // 说明拦截器是按方法注解生效的，而不是把整个 Mapper 的所有 SQL 都改写
        CmsArticle others = articleMapper.selectById(adminArticleId);
        assertTrue(others != null);
        assertEquals(Long.valueOf(ADMIN_ID), others.getAuthorId());
    }

    // ------------------------------------------------------------------

    private List<ArticleVO> queryAll() {
        IPage<ArticleVO> page = articleService.pageQuery(1, 100, new ArticleQueryDTO());
        return page.getRecords().stream().collect(Collectors.toList());
    }

    private Long createArticle(long authorId, String title) {
        CmsArticle article = new CmsArticle();
        article.setTitle(title + "-" + System.nanoTime());
        article.setSummary("数据权限测试数据");
        article.setContent("<p>正文</p>");
        article.setCategoryId(3L);
        article.setAuthorId(authorId);
        article.setStatus(ArticleStatus.DRAFT);
        article.setViewCount(0);
        articleMapper.insert(article);
        return article.getId();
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
