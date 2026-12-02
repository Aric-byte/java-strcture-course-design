package com.lab.stu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lab.stu.entity.ClassInfo;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 班级持久层：BaseMapper 提供基础 CRUD，
 * 一对多统计使用 XML 自定义查询（resources/mapper/ClassInfoMapper.xml）。
 */
@Mapper
public interface ClassInfoMapper extends BaseMapper<ClassInfo> {

    /** 查询班级列表并统计每个班级的在读学生数（LEFT JOIN 一对多统计） */
    List<ClassInfo> selectClassWithStudentCount();
}
