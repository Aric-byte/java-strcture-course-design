package com.lab.stu;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.lab.stu.common.BusinessException;
import com.lab.stu.config.SpringConfig;
import com.lab.stu.dto.StudentQueryDTO;
import com.lab.stu.entity.Student;
import com.lab.stu.service.StudentService;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 学生业务层单元测试：验证分页、多条件查询、排序白名单、业务校验与异常码。
 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class StudentServiceTest {

    @Autowired
    private StudentService studentService;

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
        jdbc().update("DELETE FROM student WHERE student_name LIKE 'UT%'");
    }

    /** 造一条测试用学生，挂在 1 号班级（外键约束要求班级必须存在） */
    private Student newStudent(String name) {
        Student s = new Student();
        s.setStudentName(name);
        s.setGender("男");
        s.setClassId(1);
        s.setMajor("软件工程");
        s.setScore(new BigDecimal("80.00"));
        s.setEnrollmentDate(LocalDate.of(2026, 9, 1));
        s.setStatus(1);
        return s;
    }

    // ================== 分页 ==================

    @Test
    public void pageQueryShouldReturnRequestedPageSize() {
        IPage<Student> page = studentService.pageQuery(1, 5, new StudentQueryDTO());
        assertEquals(5, page.getSize());
        int expected = (int) Math.min(5L, page.getTotal());
        assertEquals(expected, page.getRecords().size());
        assertTrue("应能查询到学生数据", page.getTotal() >= 1);
        // 默认按 student_id 倒序
        if (page.getRecords().size() > 1) {
            assertTrue(page.getRecords().get(0).getStudentId()
                    > page.getRecords().get(page.getRecords().size() - 1).getStudentId());
        }
    }

    /** 分页 + JOIN：列表结果应带出班级名称，而不是只有 classId */
    @Test
    public void pageQueryShouldFillClassNameByJoin() {
        IPage<Student> page = studentService.pageQuery(1, 5, new StudentQueryDTO());
        assertTrue(page.getRecords().size() > 0);
        for (Student s : page.getRecords()) {
            assertNotNull("班级名称应由 LEFT JOIN 回填", s.getClassName());
            assertNotNull("班主任应由 LEFT JOIN 回填", s.getTeacherName());
        }
    }

    @Test
    public void pageQueryShouldFilterByNameFuzzy() {
        StudentQueryDTO q = new StudentQueryDTO();
        q.setName("张");
        IPage<Student> page = studentService.pageQuery(1, 10, q);
        assertTrue(page.getRecords().size() > 0);
        for (Student s : page.getRecords()) {
            assertTrue("姓名应包含“张”：" + s.getStudentName(), s.getStudentName().contains("张"));
        }
    }

    @Test
    public void pageQueryShouldFilterByClassId() {
        StudentQueryDTO q = new StudentQueryDTO();
        q.setClassId(1);
        IPage<Student> page = studentService.pageQuery(1, 20, q);
        assertTrue(page.getRecords().size() > 0);
        for (Student s : page.getRecords()) {
            assertEquals(Integer.valueOf(1), s.getClassId());
        }
    }

    @Test
    public void pageQueryShouldRejectIllegalPage() {
        try {
            studentService.pageQuery(0, 5, new StudentQueryDTO());
            fail("页码为 0 时应抛出 BusinessException");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    @Test
    public void pageQueryShouldRejectTooLargePageSize() {
        try {
            studentService.pageQuery(1, 9999, new StudentQueryDTO());
            fail("每页条数超上限时应抛出 BusinessException");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    // ================== 排序白名单 ==================

    /** 排序白名单：score_desc 时整体降序，且首条为全表最高分 */
    @Test
    public void pageQueryShouldOrderByScoreDesc() {
        StudentQueryDTO q = new StudentQueryDTO();
        q.setOrderBy("score_desc");
        IPage<Student> page = studentService.pageQuery(1, 3, q);
        List<Student> records = page.getRecords();
        assertEquals(3, records.size());
        for (int i = 0; i < records.size() - 1; i++) {
            BigDecimal cur = records.get(i).getScore();
            BigDecimal next = records.get(i + 1).getScore();
            assertTrue("第 " + (i + 1) + " 条成绩应不小于第 " + (i + 2) + " 条",
                    cur.compareTo(next) >= 0);
        }
        BigDecimal max = jdbc().queryForObject(
                "SELECT MAX(score) FROM student", BigDecimal.class);
        assertEquals(0, records.get(0).getScore().compareTo(max));
    }

    /** 排序字段不在白名单内（注入串）应被直接拒绝，而不是拼进 SQL */
    @Test
    public void pageQueryShouldRejectIllegalOrderBy() {
        StudentQueryDTO q = new StudentQueryDTO();
        q.setOrderBy("student_id;drop table student");
        try {
            studentService.pageQuery(1, 5, q);
            fail("非法排序字段应被拒绝");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
            assertTrue(e.getMessage().contains("不支持的排序方式"));
        }
    }

    // ================== 查询与导出 ==================

    @Test
    public void getExistingShouldThrow404WhenAbsent() {
        try {
            studentService.getExisting(999999);
            fail("查询不存在的学生应抛出 BusinessException");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(404), e.getCode());
        }
    }

    /** 导出查询应与列表页共用筛选条件，且不受分页限制 */
    @Test
    public void listForExportShouldRespectFilter() {
        StudentQueryDTO q = new StudentQueryDTO();
        q.setClassId(1);
        List<Student> list = studentService.listForExport(q);
        assertTrue("导出结果不应为空", list.size() > 0);
        for (Student s : list) {
            assertEquals(Integer.valueOf(1), s.getClassId());
        }
        Integer count = jdbc().queryForObject(
                "SELECT COUNT(*) FROM student WHERE class_id = 1", Integer.class);
        assertEquals(count.intValue(), list.size());
    }

    @Test
    public void listForExportShouldRespectOrder() {
        StudentQueryDTO q = new StudentQueryDTO();
        q.setOrderBy("score_desc");
        List<Student> list = studentService.listForExport(q);
        assertTrue(list.size() > 1);
        assertTrue(list.get(0).getScore().compareTo(list.get(1).getScore()) >= 0);
    }

    // ================== 业务校验 ==================

    @Test
    public void saveStudentShouldRejectDuplicateNameInSameClass() {
        Student s = newStudent("UT重复姓名");
        assertTrue(studentService.saveStudent(s));
        assertNotNull("插入后应回填主键", s.getStudentId());
        try {
            studentService.saveStudent(newStudent("UT重复姓名"));
            fail("同班级重名应被拒绝");
        } catch (BusinessException ex) {
            assertEquals(Integer.valueOf(400), ex.getCode());
        }
    }

    /** 批量删除全部不存在的 ID：应抛 404，而不是"删除成功 共 N 条" */
    @Test
    public void removeBatchShouldThrow404WhenNoneExist() {
        try {
            studentService.removeBatch(Arrays.asList(999998, 999999));
            fail("全部 ID 不存在时应抛 404");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(404), e.getCode());
            assertTrue(e.getMessage().contains("均不存在"));
        }
    }

    /** 空集合应抛 400，而不是静默返回 0 */
    @Test
    public void removeBatchShouldRejectEmptyList() {
        try {
            studentService.removeBatch(java.util.Collections.emptyList());
            fail("空集合应抛 400");
        } catch (BusinessException e) {
            assertEquals(Integer.valueOf(400), e.getCode());
        }
    }

    /** 批量删除：返回值应为实际删除条数（部分存在时小于请求数） */
    @Test
    public void removeBatchShouldReturnActualDeletedCount() {
        Student a = newStudent("UT批量A");
        Student b = newStudent("UT批量B");
        assertTrue(studentService.saveStudent(a));
        assertTrue(studentService.saveStudent(b));
        int deleted = studentService.removeBatch(
                Arrays.asList(a.getStudentId(), b.getStudentId(), 999999));
        assertEquals(2, deleted);
    }
}
