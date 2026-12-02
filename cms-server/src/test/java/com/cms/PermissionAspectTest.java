package com.cms;

import com.cms.common.BusinessException;
import com.cms.common.Result;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.config.SpringMvcConfig;
import com.cms.controller.UserController;
import com.cms.dto.UserQueryDTO;
import com.cms.vo.LoginUserVO;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.context.web.WebAppConfiguration;

import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/** 验证 Spring AOP @RequirePerm 细粒度权限拦截切面生效 */
@RunWith(SpringRunner.class)
@WebAppConfiguration
@ContextConfiguration(classes = {SpringConfig.class, SpringMvcConfig.class})
public class PermissionAspectTest {

    @Autowired
    private UserController userController;

    @After
    public void tearDown() {
        SecurityContext.clear();
    }

    @Test
    public void shouldAllowWhenUserHasRequiredPermission() {
        LoginUserVO admin = new LoginUserVO();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setPermissions(new HashSet<>(Collections.singletonList("sys:user:list")));
        SecurityContext.set(admin);

        Result<?> res = userController.page(1, 5, new UserQueryDTO());
        assertEquals(Integer.valueOf(200), res.getCode());
    }

    @Test
    public void shouldReject403WhenUserLacksPermission() {
        LoginUserVO editor = new LoginUserVO();
        editor.setId(2L);
        editor.setUsername("editor1");
        editor.setPermissions(new HashSet<>(Collections.singletonList("cms:article:write")));
        SecurityContext.set(editor);

        try {
            userController.page(1, 5, new UserQueryDTO());
            fail("缺少 sys:user:list 权限时应被 AOP 拦截并抛 403");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(403), e.getCode());
        }
    }

    @Test
    public void shouldReject401WhenNotLoggedIn() {
        SecurityContext.clear();
        try {
            userController.page(1, 5, new UserQueryDTO());
            fail("未登录时应抛 401");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(401), e.getCode());
        }
    }
}
