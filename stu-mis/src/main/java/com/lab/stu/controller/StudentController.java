package com.lab.stu.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.lab.stu.common.BusinessException;
import com.lab.stu.common.Result;
import com.lab.stu.dto.StudentQueryDTO;
import com.lab.stu.entity.Student;
import com.lab.stu.service.StudentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

/**
 * 学生管理 RESTful 接口。
 *
 * <pre>
 * POST   /students            新增
 * DELETE /students/{id}       单条删除
 * DELETE /students            批量删除（请求体为 id 数组）
 * PUT    /students            修改
 * GET    /students/{id}       单条查询
 * GET    /students            分页 + 多条件模糊（结果带班级名称）
 * GET    /students/export     按当前筛选条件导出 CSV
 * </pre>
 */
@RestController
@RequestMapping("/students")
public class StudentController {

    @Autowired
    private StudentService studentService;

    /** 新增学生：返回数据库生成的主键，便于前端跳转详情/后续删除 */
    @PostMapping
    public Result<Integer> add(@RequestBody @Valid Student student, BindingResult br) {
        checkBinding(br);
        studentService.saveStudent(student);
        return Result.ok("新增成功", student.getStudentId());
    }

    /** 修改学生 */
    @PutMapping
    public Result<Void> update(@RequestBody @Valid Student student, BindingResult br) {
        checkBinding(br);
        if (student.getStudentId() == null) {
            throw new BusinessException(400, "修改时必须提供学号 studentId");
        }
        if (!studentService.updateById(student)) {
            throw new BusinessException(404, "学生不存在，编号：" + student.getStudentId());
        }
        return Result.ok("修改成功", null);
    }

    /** 单条删除 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        if (!studentService.removeById(id)) {
            throw new BusinessException(404, "学生不存在，编号：" + id);
        }
        return Result.ok("删除成功", null);
    }

    /** 批量删除：请求体为 id 数组，如 [5,6]；返回实际删除条数 */
    @DeleteMapping
    public Result<Integer> deleteBatch(@RequestBody List<Integer> ids) {
        int deleted = studentService.removeBatch(ids);
        return Result.ok("批量删除成功，共 " + deleted + " 条", deleted);
    }

    /** 单条查询 */
    @GetMapping("/{id}")
    public Result<Student> getById(@PathVariable Integer id) {
        return Result.ok(studentService.getExisting(id));
    }

    /** 分页 + 多条件模糊查询（结果含班级名称与班主任） */
    @GetMapping
    public Result<IPage<Student>> page(@RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "5") int size,
                                       StudentQueryDTO query) {
        return Result.ok(studentService.pageQuery(page, size, query));
    }

    /** 把 BindingResult 中的校验错误转换为统一返回/业务异常 */
    private void checkBinding(BindingResult br) {
        if (br.hasErrors()) {
            FieldError fe = br.getFieldError();
            String msg = fe == null ? "参数校验失败" : fe.getDefaultMessage();
            throw new BusinessException(400, msg);
        }
    }

    /**
     * 学生列表导出 CSV。
     *
     * <p>两个容易踩的点：<br>
     * 1. Excel 默认按 GBK 打开无 BOM 的 UTF-8 文件，中文会乱码，必须先写 BOM（\\uFEFF）；<br>
     * 2. 字段里如果出现逗号、引号或换行，不转义会把 CSV 的列冲乱，
     * 需要按 RFC 4180 用双引号包裹并把内部的双引号写成两个。</p>
     */
    @GetMapping("/export")
    public void export(StudentQueryDTO query, HttpServletResponse resp) throws IOException {
        List<Student> list = studentService.listForExport(query);

        resp.setContentType("text/csv;charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"students.csv\"");

        PrintWriter writer = resp.getWriter();
        writer.write('\uFEFF');   // UTF-8 BOM，保证 Excel 打开不乱码
        writer.write("学号,姓名,性别,班级,班主任,专业,综合成绩,入学时间,状态\r\n");
        StringBuilder sb = new StringBuilder();
        for (Student s : list) {
            sb.setLength(0);
            sb.append(s.getStudentId()).append(',')
                    .append(csv(s.getStudentName())).append(',')
                    .append(csv(s.getGender())).append(',')
                    .append(csv(s.getClassName())).append(',')
                    .append(csv(s.getTeacherName())).append(',')
                    .append(csv(s.getMajor())).append(',')
                    .append(s.getScore() == null ? "" : s.getScore().toPlainString()).append(',')
                    .append(s.getEnrollmentDate() == null ? "" : s.getEnrollmentDate().toString()).append(',')
                    .append(s.getStatus() != null && s.getStatus() == 1 ? "在读" : "毕业")
                    .append("\r\n");
            writer.write(sb.toString());
        }
        writer.flush();
    }

    /** CSV 字段转义：含逗号/引号/换行时用双引号包裹，内部双引号翻倍 */
    private String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0
                && value.indexOf('\n') < 0 && value.indexOf('\r') < 0) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
