package com.lab.stu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.stu.dto.StudentQueryDTO;
import com.lab.stu.entity.Student;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 学生持久层：继承 MyBatis-Plus 的 BaseMapper，
 * 单表 CRUD 与分页无需编写 SQL；列表页的多表联查在 XML 中扩展。
 */
@Mapper
public interface StudentMapper extends BaseMapper<Student> {

    /**
     * 分页 + 多条件查询，一次 LEFT JOIN 带出班级名称与班主任。
     *
     * <p>为什么不"先查学生、再逐个查班级"？那会退化成 N+1 次查询
     * （实验一思考题 3 讨论过）。这里用 JOIN 一次取回，分页由 MP 拦截器改写 SQL 完成。</p>
     *
     * @param page 分页参数（由 MP 分页插件自动追加 LIMIT）
     * @param q    查询条件，可为 null
     */
    IPage<Student> selectPageWithClass(Page<Student> page, @Param("q") StudentQueryDTO q);
}
