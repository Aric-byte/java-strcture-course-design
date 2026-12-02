package com.lab.stu.controller;

import com.lab.stu.common.BusinessException;
import com.lab.stu.common.Result;
import com.lab.stu.entity.ClassInfo;
import com.lab.stu.service.ClassInfoService;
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
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.List;

/**
 * 班级接口（实验二拓展项：班级—学生一对多统计与班级维护）。
 *
 * <pre>
 * GET    /classes          列表 + 在读学生数
 * POST   /classes          新增
 * PUT    /classes          修改
 * DELETE /classes/{id}     删除（有学生引用时禁止）
 * </pre>
 */
@RestController
@RequestMapping("/classes")
public class ClassInfoController {

    @Autowired
    private ClassInfoService classInfoService;

    /** 班级列表 + 各班级在读学生数 */
    @GetMapping
    public Result<List<ClassInfo>> list() {
        return Result.ok(classInfoService.listWithStudentCount());
    }

    /** 新增班级 */
    @PostMapping
    public Result<Void> add(@RequestBody @Valid ClassInfo classInfo, BindingResult br) {
        checkBinding(br);
        classInfoService.saveClass(classInfo);
        return Result.ok("新增成功", null);
    }

    /** 修改班级 */
    @PutMapping
    public Result<Void> update(@RequestBody @Valid ClassInfo classInfo, BindingResult br) {
        checkBinding(br);
        classInfoService.updateClass(classInfo);
        return Result.ok("修改成功", null);
    }

    /** 删除班级 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        classInfoService.removeClass(id);
        return Result.ok("删除成功", null);
    }

    /** 把 BindingResult 中的校验错误转换为业务异常（与 StudentController 保持一致） */
    private void checkBinding(BindingResult br) {
        if (br.hasErrors()) {
            FieldError fe = br.getFieldError();
            throw new BusinessException(400, fe == null ? "参数校验失败" : fe.getDefaultMessage());
        }
    }
}
