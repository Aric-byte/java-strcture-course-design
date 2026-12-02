package com.lab.stu.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lab.stu.entity.ClassInfo;

import java.util.List;

/**
 * 班级业务接口（拓展项：班级—学生一对多）。
 */
public interface ClassInfoService extends IService<ClassInfo> {

    /** 班级列表 + 在读学生数统计 */
    List<ClassInfo> listWithStudentCount();

    /** 新增班级：班级名称不允许重复 */
    boolean saveClass(ClassInfo classInfo);

    /**
     * 修改班级。
     *
     * <p>因为 student 表存的是 class_id 而不是班级名称，
     * 改名不会影响学生记录，无需像"按名称做逻辑外键"那样同步更新学生表。</p>
     */
    boolean updateClass(ClassInfo classInfo);

    /** 删除班级：班级下仍有学生（含已毕业）时禁止删除 */
    void removeClass(Integer classId);
}
