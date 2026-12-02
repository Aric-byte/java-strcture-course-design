package com.lab.stu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 学生实体，对应 ssm_stu_mis.student 表。
 *
 * <p>与实验一相比的两点变化：</p>
 * <ol>
 *   <li>去掉了冗余的 {@code class_name} 字段，统一用 {@code classId} 关联班级表，
 *       避免"改了班级名却忘了同步学生表"的孤儿数据；</li>
 *   <li>{@code classId} 在数据库层建立了真实外键约束，引用完整性由 DB 兜底。</li>
 * </ol>
 *
 * <p>字段与指导书 emp 表的对应关系：empName→studentName、salary→score、
 * hireDate→enrollmentDate、post→major、dept→classId。</p>
 */
@TableName("student")
public class Student implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 学号，主键自增 */
    @TableId(value = "student_id", type = IdType.AUTO)
    private Integer studentId;

    /** 姓名：非空，长度不超过 50 */
    @NotBlank(message = "学生姓名不能为空")
    @Size(max = 50, message = "姓名长度不能超过50")
    private String studentName;

    /** 性别：男 / 女 */
    @Pattern(regexp = "^$|^男$|^女$", message = "性别只能为男或女")
    private String gender;

    /** 班级编号（外键，关联 class_info.class_id） */
    private Integer classId;

    /** 专业 */
    @Size(max = 50, message = "专业名称长度不能超过50")
    private String major;

    /** 综合成绩：非空、不小于 0，且不超过 DECIMAL(10,2) 的存储上限 */
    @NotNull(message = "综合成绩不能为空")
    @DecimalMin(value = "0", message = "成绩不能为负数")
    @DecimalMax(value = "99999999.99", message = "成绩不能超过 99999999.99（列类型 DECIMAL(10,2)）")
    private BigDecimal score;

    /** 入学时间，JSON 序列化为 yyyy-MM-dd */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate enrollmentDate;

    /** 状态：1 在读，0 毕业 */
    private Integer status;

    /** 班级名称（非表字段，多表联查 / 列表展示时回填） */
    @TableField(exist = false)
    private String className;

    /** 班主任（非表字段，多表联查时回填） */
    @TableField(exist = false)
    private String teacherName;

    public Student() {
    }

    public Integer getStudentId() {
        return studentId;
    }

    public void setStudentId(Integer studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public Integer getClassId() {
        return classId;
    }

    public void setClassId(Integer classId) {
        this.classId = classId;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public LocalDate getEnrollmentDate() {
        return enrollmentDate;
    }

    public void setEnrollmentDate(LocalDate enrollmentDate) {
        this.enrollmentDate = enrollmentDate;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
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

    @Override
    public String toString() {
        return "Student{studentId=" + studentId + ", studentName='" + studentName
                + "', gender='" + gender + "', classId=" + classId + ", major='" + major
                + "', score=" + score + ", enrollmentDate=" + enrollmentDate
                + ", status=" + status + '}';
    }
}
