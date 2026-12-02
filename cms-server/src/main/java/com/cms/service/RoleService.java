package com.cms.service;

import com.cms.dto.RoleSaveDTO;
import com.cms.entity.SysPermission;
import com.cms.vo.RoleVO;

import java.util.List;

/** 角色与权限管理服务接口 */
public interface RoleService {

    List<RoleVO> listRoles();

    List<SysPermission> listPermissions();

    Long createRole(RoleSaveDTO dto);

    void assignPermissions(Long roleId, List<Long> permissionIds);
}
