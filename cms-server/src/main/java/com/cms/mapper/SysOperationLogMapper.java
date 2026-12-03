package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.SysOperationLog;
import org.apache.ibatis.annotations.Mapper;

/** 系统操作日志持久层 */
@Mapper
public interface SysOperationLogMapper extends BaseMapper<SysOperationLog> {
}
