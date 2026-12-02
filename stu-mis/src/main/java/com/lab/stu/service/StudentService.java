package com.lab.stu.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.lab.stu.dto.StudentQueryDTO;
import com.lab.stu.entity.Student;

import java.util.List;

/**
 * 学生业务接口。继承 MP 的 IService 获得通用 CRUD 能力，
 * 并扩展分页多条件查询（带班级名）、批量删除与事务验证方法。
 */
public interface StudentService extends IService<Student> {

    /** 分页 + 多条件模糊查询，结果带班级名称与班主任 */
    IPage<Student> pageQuery(int page, int size, StudentQueryDTO query);

    /** 导出用查询：条件与列表页一致，不分页，最多 1 万条 */
    List<Student> listForExport(StudentQueryDTO query);

    /** 新增学生（含"同班级内不允许重名"的业务规则） */
    boolean saveStudent(Student student);

    /** 批量删除：返回实际删除条数；空集合抛 400，ID 全部不存在抛 404 */
    int removeBatch(List<Integer> ids);

    /** 按主键查询，不存在时抛 BusinessException(404) */
    Student getExisting(Integer id);

    // ===================== 任务 6.5：事务验证方法 =====================

    /** 标准事务方法：插入后抛运行时异常，验证回滚（rollbackFor = Exception.class） */
    void saveWithTx(Student student);

    /** 未指定 rollbackFor：插入后抛受检异常，验证「不回滚」 */
    void saveWithTxChecked(Student student) throws Exception;

    /** 异常被 try-catch 吞掉：验证事务「失效」 */
    void saveWithTxCaught(Student student);

    /** 方法内部自调用：绕过 AOP 代理，验证事务「失效」 */
    void saveBySelfInvoke(Student student);
}
