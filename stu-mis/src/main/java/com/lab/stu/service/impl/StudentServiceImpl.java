package com.lab.stu.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lab.stu.common.BusinessException;
import com.lab.stu.dto.StudentQueryDTO;
import com.lab.stu.entity.Student;
import com.lab.stu.mapper.StudentMapper;
import com.lab.stu.service.StudentService;
import org.apache.log4j.Logger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 学生业务实现。
 *
 * <p>分页列表走 XML 的 LEFT JOIN 一次取回班级信息，避免 N+1；
 * 其余单表操作交给 MyBatis-Plus 的 BaseMapper。</p>
 */
@Service
public class StudentServiceImpl extends ServiceImpl<StudentMapper, Student> implements StudentService {

    private static final Logger log = Logger.getLogger(StudentServiceImpl.class);

    /** 单页最大条数，防止恶意大分页拖垮数据库 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 导出上限：一次最多导出 1 万条，避免全表查询把内存打满 */
    private static final int EXPORT_LIMIT = 10000;

    @Override
    public IPage<Student> pageQuery(int page, int size, StudentQueryDTO query) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于等于 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页条数必须在 1~" + MAX_PAGE_SIZE + " 之间");
        }
        StudentQueryDTO q = query == null ? new StudentQueryDTO() : query;
        checkOrderBy(q.getOrderBy());
        return baseMapper.selectPageWithClass(new Page<>(page, size), q);
    }

    /**
     * 导出查询：与列表页共用同一套筛选条件与同一条 SQL，只是不分页。
     *
     * <p>把 size 放大到 EXPORT_LIMIT 复用分页 SQL，好处是导出结果的字段
     * （含班级名称）与列表页完全一致，不会出现"导出少了列"的问题。</p>
     */
    @Override
    public List<Student> listForExport(StudentQueryDTO query) {
        StudentQueryDTO q = query == null ? new StudentQueryDTO() : query;
        checkOrderBy(q.getOrderBy());
        IPage<Student> page = baseMapper.selectPageWithClass(new Page<>(1, EXPORT_LIMIT), q);
        List<Student> records = page.getRecords();
        if (records.size() >= EXPORT_LIMIT) {
            log.warn("导出结果达到上限 " + EXPORT_LIMIT + " 条，可能存在静默截断");
        }
        return records;
    }

    /**
     * 排序白名单校验。
     *
     * <p>反面写法：在 XML 里写 {@code ORDER BY ${orderBy}}，攻击者传
     * {@code orderBy=student_id;drop table student} 即可造成注入。
     * 排序字段属于"标识符"，无法用 #{} 预编译，因此只能白名单校验。</p>
     */
    private void checkOrderBy(String orderBy) {
        if (StringUtils.isBlank(orderBy)) {
            return;   // 默认按 student_id DESC
        }
        String key = orderBy.trim();
        switch (key) {
            case "studentId_desc":
            case "score_asc":
            case "score_desc":
            case "enrollmentDate_asc":
            case "enrollmentDate_desc":
                return;
            default:
                throw new BusinessException(400, "不支持的排序方式：" + orderBy
                        + "，可选值：studentId_desc、score_asc、score_desc、"
                        + "enrollmentDate_asc、enrollmentDate_desc");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveStudent(Student student) {
        // 业务规则：同一班级内不允许重名（不同班级允许同名）
        LambdaQueryWrapper<Student> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Student::getStudentName, student.getStudentName())
                .eq(student.getClassId() != null, Student::getClassId, student.getClassId());
        if (baseMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400,
                    "班级编号【" + student.getClassId() + "】下已存在同名学生：" + student.getStudentName());
        }
        if (student.getStatus() == null) {
            student.setStatus(1);
        }
        return baseMapper.insert(student) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int removeBatch(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(400, "请选择要删除的学生");
        }
        // 去重：重复 ID 会让"实际删除数 < 请求数"的告警误报
        List<Integer> distinct = ids.stream().distinct().collect(Collectors.toList());
        Long exist = baseMapper.selectCount(new LambdaQueryWrapper<Student>()
                .in(Student::getStudentId, distinct));
        if (exist == null || exist == 0) {
            // 若不做校验，这里会返回"批量删除成功，共 N 条"，属于静默谎报
            throw new BusinessException(404,
                    "所选 " + distinct.size() + " 名学生均不存在，未删除任何数据");
        }
        int deleted = baseMapper.deleteBatchIds(distinct);
        if (deleted < distinct.size()) {
            log.warn("批量删除部分成功：请求 " + distinct.size() + " 条，实际删除 " + deleted + " 条");
        }
        return deleted;
    }

    @Override
    public Student getExisting(Integer id) {
        Student student = baseMapper.selectById(id);
        if (student == null) {
            throw new BusinessException(404, "学生不存在，编号：" + id);
        }
        return student;
    }

    // ===================== 任务 6.5：事务验证方法 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveWithTx(Student student) {
        baseMapper.insert(student);
        log.info("【事务验证】saveWithTx 已插入 studentId=" + student.getStudentId() + "，即将抛出运行时异常");
        int i = 1 / 0;
    }

    @Override
    @Transactional
    public void saveWithTxChecked(Student student) throws Exception {
        baseMapper.insert(student);
        log.info("【事务验证】saveWithTxChecked 已插入 studentId=" + student.getStudentId());
        throw new Exception("模拟受检异常：默认规则下不回滚");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveWithTxCaught(Student student) {
        baseMapper.insert(student);
        try {
            int i = 1 / 0;
        } catch (ArithmeticException e) {
            log.warn("【事务验证】saveWithTxCaught 已吞掉异常：" + e.getMessage());
        }
    }

    @Override
    public void saveBySelfInvoke(Student student) {
        log.info("【事务验证】saveBySelfInvoke 通过 this 调用 saveWithTx，不经过代理");
        saveWithTx(student);
    }
}
