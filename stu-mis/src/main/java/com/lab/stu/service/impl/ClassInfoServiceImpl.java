package com.lab.stu.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lab.stu.common.BusinessException;
import com.lab.stu.entity.ClassInfo;
import com.lab.stu.entity.Student;
import com.lab.stu.mapper.ClassInfoMapper;
import com.lab.stu.mapper.StudentMapper;
import com.lab.stu.service.ClassInfoService;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 班级业务实现。
 *
 * <p>student 表通过 class_id 外键引用 class_info，引用完整性由数据库外键约束兜底；
 * 业务层在删除前额外给出友好提示，避免直接把 SQL 外键错误抛给前端。</p>
 */
@Service
public class ClassInfoServiceImpl extends ServiceImpl<ClassInfoMapper, ClassInfo>
        implements ClassInfoService {

    private static final Logger log = Logger.getLogger(ClassInfoServiceImpl.class);

    @Autowired
    private StudentMapper studentMapper;

    @Override
    public List<ClassInfo> listWithStudentCount() {
        return baseMapper.selectClassWithStudentCount();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveClass(ClassInfo classInfo) {
        checkNameUnique(classInfo.getClassName(), null);
        if (classInfo.getStatus() == null) {
            classInfo.setStatus(1);
        }
        return baseMapper.insert(classInfo) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateClass(ClassInfo classInfo) {
        if (classInfo.getClassId() == null) {
            throw new BusinessException(400, "修改时必须提供班级编号 classId");
        }
        ClassInfo exist = baseMapper.selectById(classInfo.getClassId());
        if (exist == null) {
            throw new BusinessException(404, "班级不存在，编号：" + classInfo.getClassId());
        }
        checkNameUnique(classInfo.getClassName(), classInfo.getClassId());
        return baseMapper.updateById(classInfo) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeClass(Integer classId) {
        ClassInfo exist = baseMapper.selectById(classId);
        if (exist == null) {
            throw new BusinessException(404, "班级不存在，编号：" + classId);
        }
        // 含已毕业学生：一旦删除班级，这些学生的 class_id 将指向不存在的班级
        Long studentCount = studentMapper.selectCount(new LambdaQueryWrapper<Student>()
                .eq(Student::getClassId, classId));
        if (studentCount != null && studentCount > 0) {
            throw new BusinessException(400,
                    "该班级下仍有 " + studentCount + " 名学生（含已毕业），请先调整学生所属班级");
        }
        baseMapper.deleteById(classId);
        log.info("删除班级：" + exist.getClassName() + "（" + classId + "）");
    }

    /** 班级名称唯一性校验，excludeId 用于修改时排除自身 */
    private void checkNameUnique(String className, Integer excludeId) {
        LambdaQueryWrapper<ClassInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ClassInfo::getClassName, className);
        if (excludeId != null) {
            wrapper.ne(ClassInfo::getClassId, excludeId);
        }
        if (baseMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "班级已存在：" + className);
        }
    }
}
