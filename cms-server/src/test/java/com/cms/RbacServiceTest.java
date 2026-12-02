package com.cms;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.LoginDTO;
import com.cms.dto.RegisterDTO;
import com.cms.dto.RoleSaveDTO;
import com.cms.dto.UserQueryDTO;
import com.cms.entity.SysPermission;
import com.cms.service.AuthService;
import com.cms.service.RoleService;
import com.cms.service.UserService;
import com.cms.vo.LoginUserVO;
import com.cms.vo.RoleVO;
import com.cms.vo.UserVO;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** CMS v0.2 用户管理与 RBAC 角色/权限单元测试 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class RbacServiceTest {

    @Autowired
    private UserService userService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private AuthService authService;

    @Autowired
    private DataSource dataSource;

    @After
    public void cleanUp() {
        SecurityContext.clear();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM sys_user_role WHERE user_id IN (SELECT id FROM sys_user WHERE username LIKE 'ut_%')");
        jdbc.update("DELETE FROM sys_user WHERE username LIKE 'ut_%'");
        jdbc.update("DELETE FROM sys_role_permission WHERE role_id IN (SELECT id FROM sys_role WHERE role_code LIKE 'UT_%')");
        jdbc.update("DELETE FROM sys_role WHERE role_code LIKE 'UT_%'");
    }

    @Test
    public void userPageQueryShouldBatchFillRoles() {
        IPage<UserVO> page = userService.pageQuery(1, 10, new UserQueryDTO());
        assertTrue("至少应查到 3 个种子用户", page.getTotal() >= 3);
        UserVO admin = page.getRecords().stream()
                .filter(u -> "admin".equals(u.getUsername()))
                .findFirst().orElse(null);
        assertTrue("应包含 admin 用户", admin != null);
        assertTrue("应批量回填 ADMIN 角色", admin.getRoles().contains("ADMIN"));
    }

    @Test
    public void assignRolesShouldTakeEffectOnNextLogin() {
        RegisterDTO reg = new RegisterDTO();
        reg.setUsername("ut_rbac_user");
        reg.setPassword("123456");
        reg.setNickname("RBAC测试用户");
        Long uid = authService.register(reg);

        // 分配 AUDITOR(3) 角色后，应具备 cms:article:audit 权限
        userService.assignRoles(uid, Collections.singletonList(3L));

        LoginDTO login = new LoginDTO();
        login.setUsername("ut_rbac_user");
        login.setPassword("123456");
        LoginUserVO vo = authService.login(login);
        assertTrue(vo.getRoles().contains("AUDITOR"));
        assertTrue(vo.getPermissions().contains("cms:article:audit"));
        assertFalse(vo.getPermissions().contains("sys:user:manage"));
    }

    @Test
    public void disableAdminShouldBeRejected() {
        try {
            userService.updateStatus(1L, 0);
            fail("禁用 admin 账号应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void deleteUserShouldBeLogicalDelete() {
        RegisterDTO reg = new RegisterDTO();
        reg.setUsername("ut_del_user");
        reg.setPassword("123456");
        reg.setNickname("待逻辑删除用户");
        Long uid = authService.register(reg);

        userService.deleteUser(uid);

        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Integer deletedFlag = jdbc.queryForObject(
                "SELECT deleted FROM sys_user WHERE id = ?", Integer.class, uid);
        assertEquals("逻辑删除后数据库 deleted 字段应为 1", Integer.valueOf(1), deletedFlag);
    }

    @Test
    public void createRoleAndAssignPermissionsShouldWork() {
        RoleSaveDTO dto = new RoleSaveDTO();
        dto.setRoleCode("UT_REVIEWER");
        dto.setRoleName("测试审稿人");
        dto.setRemark("单测角色");
        Long roleId = roleService.createRole(dto);

        roleService.assignPermissions(roleId, Arrays.asList(4L, 6L, 8L));

        List<RoleVO> roles = roleService.listRoles();
        RoleVO created = roles.stream().filter(r -> roleId.equals(r.getId())).findFirst().orElse(null);
        assertTrue(created != null);
        assertEquals(3, created.getPermissions().size());
        assertTrue(created.getPermissions().contains("cms:article:audit"));

        List<SysPermission> perms = roleService.listPermissions();
        assertTrue("系统权限点至少 11 项", perms.size() >= 11);
    }
}
