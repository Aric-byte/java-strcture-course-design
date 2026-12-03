package com.cms;

import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.dto.LoginDTO;
import com.cms.dto.OpLogQueryDTO;
import com.cms.dto.RegisterDTO;
import com.cms.dto.UserQueryDTO;
import com.cms.service.ArticleService;
import com.cms.service.AuthService;
import com.cms.service.OperationLogService;
import com.cms.service.RoleService;
import com.cms.service.UserService;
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
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/** CMS v1.0 边界条件、异常状态流转与健壮性补充单元测试（10 项） */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class EdgeCaseValidationTest {

    @Autowired
    private ArticleService articleService;

    @Autowired
    private UserService userService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private AuthService authService;

    @Autowired
    private OperationLogService operationLogService;

    @Autowired
    private DataSource dataSource;

    @Before
    public void setUp() {
        LoginUserVO admin = new LoginUserVO();
        admin.setId(1L);
        admin.setUsername("admin");
        SecurityContext.set(admin);
    }

    @After
    public void tearDown() {
        SecurityContext.clear();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM cms_article WHERE title LIKE 'UT_EDGE_%'");
        jdbc.update("DELETE FROM sys_user_role WHERE user_id IN (SELECT id FROM sys_user WHERE username LIKE 'ut_edge_%')");
        jdbc.update("DELETE FROM sys_user WHERE username LIKE 'ut_edge_%'");
    }

    @Test
    public void articlePageShouldRejectZeroPage() {
        try {
            articleService.pageQuery(0, 10, new ArticleQueryDTO());
            fail("page=0 应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void articlePageShouldRejectOversizedPageSize() {
        try {
            articleService.pageQuery(1, 101, new ArticleQueryDTO());
            fail("size=101 应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void draftArticleCannotBeAuditedDirectly() {
        Long id = createDraft("UT_EDGE_草稿直审");
        ArticleAuditDTO audit = new ArticleAuditDTO();
        audit.setApproved(true);
        try {
            articleService.audit(id, audit);
            fail("草稿直接审核应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void draftArticleCannotBeOfflined() {
        Long id = createDraft("UT_EDGE_草稿下架");
        try {
            articleService.offline(id);
            fail("非发布文章下架应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void batchDeleteEmptyListShouldThrow400() {
        try {
            articleService.batchDelete(Collections.emptyList());
            fail("空集合批量删除应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void batchDeleteAllNonExistentShouldThrow404() {
        try {
            articleService.batchDelete(Arrays.asList(999998L, 999999L));
            fail("全部不存在的 ID 应抛 404");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(404), e.getCode());
        }
    }

    @Test
    public void disabledUserShouldBeRejectedOnLoginWith403() {
        RegisterDTO reg = new RegisterDTO();
        reg.setUsername("ut_edge_disabled");
        reg.setPassword("123456");
        reg.setNickname("禁用测试用户");
        Long uid = authService.register(reg);
        userService.updateStatus(uid, 0);

        LoginDTO login = new LoginDTO();
        login.setUsername("ut_edge_disabled");
        login.setPassword("123456");
        try {
            authService.login(login);
            fail("被禁用账号登录应抛 403");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(403), e.getCode());
        }
    }

    @Test
    public void assignNonExistentRoleShouldThrow400() {
        try {
            userService.assignRoles(2L, Collections.singletonList(99999L));
            fail("分配不存在的角色应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void assignNonExistentPermissionToRoleShouldThrow400() {
        try {
            roleService.assignPermissions(2L, Collections.singletonList(99999L));
            fail("分配不存在的权限应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void userAndLogPageShouldRejectIllegalPaging() {
        try {
            userService.pageQuery(1, 0, new UserQueryDTO());
            fail("用户分页 size=0 应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
        try {
            operationLogService.pageQuery(-1, 10, new OpLogQueryDTO());
            fail("日志分页 page=-1 应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    private Long createDraft(String title) {
        ArticleSaveDTO dto = new ArticleSaveDTO();
        dto.setTitle(title);
        dto.setSummary("边界单测");
        dto.setContent("<p>内容</p>");
        dto.setCategoryId(3L);
        return articleService.create(dto);
    }
}
