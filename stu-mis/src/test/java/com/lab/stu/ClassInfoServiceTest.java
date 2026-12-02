package com.lab.stu;

import com.lab.stu.common.BusinessException;
import com.lab.stu.config.SpringConfig;
import com.lab.stu.entity.ClassInfo;
import com.lab.stu.service.ClassInfoService;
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
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 班级业务层单元测试：重名校验、删除前引用检查、修改不存在的班级、一对多统计。
 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class ClassInfoServiceTest {

    @Autowired
    private ClassInfoService classInfoService;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbc;

    private JdbcTemplate jdbc() {
        if (jdbc == null) {
            jdbc = new JdbcTemplate(dataSource);
        }
        return jdbc;
    }

    @After
    public void cleanUp() {
        jdbc().update("DELETE FROM class_info WHERE class_name LIKE 'UT%'");
    }

    private ClassInfo newClass(String name) {
        ClassInfo c = new ClassInfo();
        c.setClassName(name);
        c.setTeacherName("测试老师");
        c.setDeptName("计算机学院");
        return c;
    }

    @Test
    public void saveClassShouldRejectDuplicateName() {
        assertTrue(classInfoService.saveClass(newClass("UT测试班级")));
        try {
            classInfoService.saveClass(newClass("UT测试班级"));
            fail("班级重名应被拒绝");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
            assertTrue(e.getMessage().contains("已存在"));
        }
    }

    /**
     * 删除仍有学生的班级应被拒绝。
     *
     * <p>1 号班级（软工2301）在初始化脚本中有 4 名学生，且 student.class_id 上有真实外键约束，
     * 这里验证业务层在触发数据库外键错误之前就给出友好提示。</p>
     */
    @Test
    public void removeClassShouldRejectWhenStudentsExist() {
        Integer classId = jdbc().queryForObject(
                "SELECT class_id FROM class_info WHERE class_name = '软工2301'", Integer.class);
        try {
            classInfoService.removeClass(classId);
            fail("班级下仍有学生时不应允许删除");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
            assertTrue("提示中应包含学生数量", e.getMessage().contains("名学生"));
        }
    }

    @Test
    public void removeClassShouldSucceedWhenEmpty() {
        ClassInfo c = newClass("UT空班级");
        assertTrue(classInfoService.saveClass(c));
        // 新建班级无学生，应可删除
        classInfoService.removeClass(c.getClassId());
        Integer left = jdbc().queryForObject(
                "SELECT COUNT(*) FROM class_info WHERE class_id = ?", Integer.class, c.getClassId());
        assertEquals(Integer.valueOf(0), left);
    }

    @Test
    public void updateClassShouldThrow404WhenAbsent() {
        ClassInfo c = newClass("UT不存在");
        c.setClassId(999999);
        try {
            classInfoService.updateClass(c);
            fail("修改不存在的班级应抛 404");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(404), e.getCode());
        }
    }

    /** 一对多统计：列表应带出每个班级的在读学生数，无学生的班级显示 0 */
    @Test
    public void listWithStudentCountShouldReturnCounts() {
        List<ClassInfo> list = classInfoService.listWithStudentCount();
        assertTrue("应能查到班级列表", list.size() >= 4);
        Integer expect = jdbc().queryForObject(
                "SELECT COUNT(*) FROM student WHERE class_id = 1 AND status = 1", Integer.class);
        ClassInfo cls = list.stream()
                .filter(c -> Integer.valueOf(1).equals(c.getClassId()))
                .findFirst().orElse(null);
        assertTrue("应包含 1 号班级", cls != null);
        assertEquals("1 号班级的在读学生数应与库中一致",
                expect.longValue(), cls.getStudentCount().longValue());
    }
}
