package com.lab.stu.dto;

import java.math.BigDecimal;

/**
 * 学生列表查询条件（多条件模糊 + 成绩区间 + 排序白名单）。
 *
 * <p>作为 GET /students 的查询参数对象，SpringMVC 会自动完成
 * name / gender / classId 等请求参数到本对象的属性绑定。</p>
 */
public class StudentQueryDTO {

    /** 姓名，模糊匹配 */
    private String name;
    /** 性别，精确匹配 */
    private String gender;
    /** 班级编号，精确匹配 */
    private Integer classId;
    /** 在读状态：1 在读 / 0 毕业 */
    private Integer status;
    /** 成绩下限 */
    private BigDecimal minScore;
    /** 成绩上限 */
    private BigDecimal maxScore;
    /**
     * 排序方式，只接受白名单内的固定值：
     * studentId_desc（默认）、score_asc、score_desc、
     * enrollmentDate_asc、enrollmentDate_desc。
     *
     * <p>注意：排序字段不能直接拼进 SQL（${} 拼接就是注入点），
     * 必须由服务端用白名单映射成固定的列名——见 StudentMapper.xml 中的 choose 分支。</p>
     */
    private String orderBy;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public BigDecimal getMinScore() {
        return minScore;
    }

    public void setMinScore(BigDecimal minScore) {
        this.minScore = minScore;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public String getOrderBy() {
        return orderBy;
    }

    public void setOrderBy(String orderBy) {
        this.orderBy = orderBy;
    }

    /** 是否指定了姓名条件（供 XML 的 if 使用） */
    public boolean hasName() {
        return name != null && !name.trim().isEmpty();
    }

    /** 是否指定了性别条件 */
    public boolean hasGender() {
        return gender != null && !gender.trim().isEmpty();
    }
}
