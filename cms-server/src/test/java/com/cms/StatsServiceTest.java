package com.cms;

import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.service.StatsService;
import com.cms.vo.LoginUserVO;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 成员 C 分角色统计看板单元测试 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class StatsServiceTest {

    @Autowired
    private StatsService statsService;

    @Before
    public void setUp() {
        LoginUserVO admin = new LoginUserVO();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRoles(Set.of("ADMIN"));
        SecurityContext.set(admin);
    }

    @After
    public void tearDown() {
        SecurityContext.clear();
    }

    @Test
    public void testDashboardStats() {
        Map<String, Object> stats = statsService.getDashboardStats();
        assertNotNull(stats.get("totalArticles"));
        assertNotNull(stats.get("publishedCount"));
        assertNotNull(stats.get("categoryDistribution"));
        assertNotNull(stats.get("topArticles"));
        assertTrue(((Number) stats.get("totalArticles")).longValue() >= 1L);
    }
}
