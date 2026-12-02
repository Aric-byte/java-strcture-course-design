package com.cms;

import com.cms.common.BusinessException;
import com.cms.config.SpringConfig;
import com.cms.dto.LoginDTO;
import com.cms.dto.RegisterDTO;
import com.cms.entity.SysUser;
import com.cms.mapper.SysUserMapper;
import com.cms.service.AuthService;
import com.cms.vo.LoginUserVO;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** CMS v0.1 认证与 MyBatis-Plus 自动填充单元测试 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private DataSource dataSource;

    @After
    public void cleanUp() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM sys_user_role WHERE user_id IN (SELECT id FROM sys_user WHERE username LIKE 'ut_%')");
        jdbc.update("DELETE FROM sys_user WHERE username LIKE 'ut_%'");
    }

    @Test
    public void seedAdminShouldLoginWithRolesAndPermissions() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("admin");
        dto.setPassword("123456");

        LoginUserVO vo = authService.login(dto);
        assertEquals("admin", vo.getUsername());
        assertTrue("管理员应拥有 ADMIN 角色", vo.getRoles().contains("ADMIN"));
        assertTrue("管理员应拥有审核权限", vo.getPermissions().contains("cms:article:audit"));
    }

    @Test
    public void wrongPasswordShouldThrow401() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("admin");
        dto.setPassword("wrongpass");
        try {
            authService.login(dto);
            fail("密码错误应抛出 401 BusinessException");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(401), e.getCode());
        }
    }

    @Test
    public void registerShouldAutoFillAndHashPasswordThenLogin() {
        RegisterDTO reg = new RegisterDTO();
        reg.setUsername("ut_editor");
        reg.setPassword("abc123456");
        reg.setNickname("单测编辑");
        reg.setEmail("ut@cms.local");

        Long userId = authService.register(reg);
        assertNotNull("注册应返回自增主键", userId);

        SysUser saved = sysUserMapper.selectById(userId);
        assertNotNull("createTime 应由 MetaObjectHandler 自动填充", saved.getCreateTime());
        assertNotNull("updateTime 应由 MetaObjectHandler 自动填充", saved.getUpdateTime());
        assertEquals("system", saved.getCreateBy());

        LoginDTO login = new LoginDTO();
        login.setUsername("ut_editor");
        login.setPassword("abc123456");
        LoginUserVO vo = authService.login(login);
        assertEquals("ut_editor", vo.getUsername());
        assertTrue("新注册用户默认应分配 EDITOR 角色", vo.getRoles().contains("EDITOR"));
    }

    @Test
    public void duplicateUsernameShouldThrow400() {
        RegisterDTO reg = new RegisterDTO();
        reg.setUsername("admin");
        reg.setPassword("123456");
        reg.setNickname("重复管理员");
        try {
            authService.register(reg);
            fail("重复用户名应抛出 400 BusinessException");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }
}
