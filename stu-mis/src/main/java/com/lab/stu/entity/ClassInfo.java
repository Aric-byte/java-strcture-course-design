package com.lab.stu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * 班级实体，对应 ssm_stu_mis.class_info 表（实验二拓展项：班级—学生一对多）。
 *
 * <p>对应指导书中的 dept 部门表。</p>
 */
@TableName("class_info")
public class ClassInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "class_id", type = IdType.AUTO)
    private Integer classId;

    @NotBlank(message = "班级名称不能为空")
    @Size(max = 50, message = "班级名称长度不能超过50")
    private String className;

    /** 班主任 */
    @Size(max = 50, message = "班主任姓名长度不能超过50")
    private String teacherName;

    /** 所属院系 */
    @Size(max = 50, message = "院系名称长度不能超过50")
    private String deptName;

    /** 建班时间 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate createTime;

    /** 状态：1 启用，0 停用 */
    private Integer status;

    /** 该班级在读学生数（非表字段，由 XML 关联查询回填） */
    @TableField(exist = false)
    private Long studentCount;

    public Integer getClassId() {
        return classId;
    }

    public void setClassId(Integer classId) {
        this.classId = classId;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public String getTeacherName() {
        return teacherName;
    }

    public void setTeacherName(String teacherName) {
        this.teacherName = teacherName;
    }

    public String getDeptName() {
        return deptName;
    }

    public void setDeptName(String deptName) {
        this.deptName = deptName;
    }

    public LocalDate getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDate createTime) {
        this.createTime = createTime;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getStudentCount() {
        return studentCount;
    }

    public void setStudentCount(Long studentCount) {
        this.studentCount = studentCount;
    }

    @Override
    public String toString() {
        return "ClassInfo{classId=" + classId + ", className='" + className
                + "', teacherName='" + teacherName + "', deptName='" + deptName
                + "', createTime=" + createTime + ", status=" + status + '}';
    }
}
