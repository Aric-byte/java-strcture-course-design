package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;

/** 权限点持久层 */
@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {
}
