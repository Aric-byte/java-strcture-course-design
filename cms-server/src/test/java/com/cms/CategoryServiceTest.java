package com.cms;

import com.cms.common.BusinessException;
import com.cms.config.SpringConfig;
import com.cms.dto.CategorySaveDTO;
import com.cms.service.CategoryService;
import com.cms.vo.CategoryTreeVO;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** CMS v0.3 多级分类树管理单元测试 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class CategoryServiceTest {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private DataSource dataSource;

    @After
    public void cleanUp() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM cms_category WHERE name LIKE 'UT_%'");
    }

    @Test
    public void listTreeShouldReturnHierarchyWithArticleCounts() {
        List<CategoryTreeVO> roots = categoryService.listTree(1);
        assertTrue("至少应有 2 个顶级分类", roots.size() >= 2);
        CategoryTreeVO tech = roots.stream()
                .filter(c -> "技术专栏".equals(c.getName()))
                .findFirst().orElse(null);
        assertNotNull(tech);
        assertTrue("技术专栏下应挂有子分类", tech.getChildren().size() >= 2);
        CategoryTreeVO javaCat = tech.getChildren().stream()
                .filter(c -> "Java 后端".equals(c.getName()))
                .findFirst().orElse(null);
        assertNotNull(javaCat);
        assertTrue("Java 后端分类应统计出关联文章数", javaCat.getArticleCount() >= 1);
    }

    @Test
    public void createAndPreventDuplicateOrCycleAndDeleteWithProtection() {
        CategorySaveDTO parentDto = new CategorySaveDTO();
        parentDto.setParentId(0L);
        parentDto.setName("UT_父分类");
        parentDto.setSortOrder(10);
        Long parentId = categoryService.create(parentDto);

        // 同级重名拒绝
        try {
            categoryService.create(parentDto);
            fail("同级重名分类应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }

        // 创建子分类
        CategorySaveDTO childDto = new CategorySaveDTO();
        childDto.setParentId(parentId);
        childDto.setName("UT_子分类");
        Long childId = categoryService.create(childDto);

        // 禁止将父分类的 parentId 设为子分类（防环）
        CategorySaveDTO cycleDto = new CategorySaveDTO();
        cycleDto.setParentId(childId);
        cycleDto.setName("UT_父分类");
        try {
            categoryService.update(parentId, cycleDto);
            fail("父分类设为子孙节点应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }

        // 删除仍有子分类的父分类应被拒绝
        try {
            categoryService.delete(parentId);
            fail("含子分类时删除应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }

        // 先删子分类再删父分类应成功逻辑删除
        categoryService.delete(childId);
        categoryService.delete(parentId);

        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Integer deleted = jdbc.queryForObject(
                "SELECT deleted FROM cms_category WHERE id = ?", Integer.class, parentId);
        assertEquals(Integer.valueOf(1), deleted);
    }

    @Test
    public void deleteCategoryWithArticlesShouldBeRejected() {
        // 3 号分类（Java 后端）在种子数据下关联有文章
        try {
            categoryService.delete(3L);
            fail("关联文章的分类不允许删除");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
            assertTrue(e.getMessage().contains("文章"));
        }
    }
}
