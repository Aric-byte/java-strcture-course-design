package com.lab.stu;

import com.lab.stu.config.SpringConfig;
import com.lab.stu.entity.Student;
import com.lab.stu.service.StudentService;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;

import static org.junit.Assert.assertEquals;

/**
 * 任务 6.5 声明式事务验证：分别验证回滚成功与三类「事务失效」场景。
 *
 * <p>断言方式：对比方法执行前后 student 表总记录数，确认数据是否真正落库。</p>
 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class TransactionTest {

    @Autowired
    private StudentService studentService;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbc;

    /** 事务验证证据文件：以 UTF-8 落盘，便于直接引用到实验报告 */
    private static final String EVIDENCE = "target/tx-evidence.txt";

    private void evidence(String line) {
        try {
            Files.write(Paths.get(EVIDENCE),
                    (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // 证据文件写入失败不影响测试结论
        }
        System.out.println(line);
    }

    @BeforeClass
    public static void clearEvidence() throws IOException {
        Files.deleteIfExists(Paths.get(EVIDENCE));
    }

    @Before
    public void setUp() {
        jdbc = new JdbcTemplate(dataSource);
    }

    @After
    public void cleanUp() {
        jdbc.update("DELETE FROM student WHERE student_name LIKE 'TX%'");
    }

    private int count() {
        Integer c = jdbc.queryForObject("SELECT COUNT(*) FROM student", Integer.class);
        return c == null ? 0 : c;
    }

    private Student newStudent(String name) {
        Student s = new Student();
        s.setStudentName(name);
        s.setGender("女");
        s.setClassId(2);
        s.setMajor("事务验证专业");
        s.setScore(new BigDecimal("66.00"));
        s.setEnrollmentDate(LocalDate.of(2026, 9, 1));
        s.setStatus(1);
        return s;
    }

    /** 场景 1：@Transactional(rollbackFor = Exception.class) + 运行时异常 → 回滚 */
    @Test
    public void runtimeExceptionShouldRollback() {
        int before = count();
        try {
            studentService.saveWithTx(newStudent("TX回滚"));
        } catch (ArithmeticException ignored) {
            // 预期异常：1/0
        }
        assertEquals("运行时异常应触发回滚，记录数不变", before, count());
        evidence("[事务验证-1] 运行时异常 + rollbackFor：记录数 " + before + " → " + count() + "（已回滚）");
    }

    /** 场景 2：未指定 rollbackFor + 受检异常 → 不回滚（事务失效之一） */
    @Test
    public void checkedExceptionShouldNotRollback() {
        int before = count();
        try {
            studentService.saveWithTxChecked(newStudent("TX受检异常"));
        } catch (Exception ignored) {
            // 预期受检异常
        }
        assertEquals("受检异常默认不回滚，记录数应 +1", before + 1, count());
        evidence("[事务验证-2] 受检异常 + 未指定 rollbackFor：记录数 " + before + " → " + count() + "（未回滚）");
    }

    /** 场景 3：异常被 try-catch 吞掉 → 不回滚（事务失效之二） */
    @Test
    public void caughtExceptionShouldNotRollback() {
        int before = count();
        studentService.saveWithTxCaught(newStudent("TX吞异常"));
        assertEquals("异常被吞掉，事务感知不到，记录数应 +1", before + 1, count());
        evidence("[事务验证-3] 异常被 catch 吞掉：记录数 " + before + " → " + count() + "（未回滚）");
    }

    /** 场景 4：方法内部 this 自调用 → 绕过 AOP 代理，事务不生效（事务失效之三） */
    @Test
    public void selfInvocationShouldNotRollback() {
        int before = count();
        try {
            studentService.saveBySelfInvoke(newStudent("TX自调用"));
        } catch (ArithmeticException ignored) {
            // 内部 saveWithTx 抛出的 1/0
        }
        assertEquals("自调用绕过代理，事务不生效，记录数应 +1", before + 1, count());
        evidence("[事务验证-4] this 自调用绕过代理：记录数 " + before + " → " + count() + "（未回滚）");
    }
}
