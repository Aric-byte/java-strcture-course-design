package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cms.common.BusinessException;
import com.cms.dto.RoleSaveDTO;
import com.cms.entity.SysPermission;
import com.cms.entity.SysRole;
import com.cms.mapper.SysPermissionMapper;
import com.cms.mapper.SysRoleMapper;
import com.cms.service.RoleService;
import com.cms.vo.RoleVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 角色与权限管理业务实现 */
@Service
public class RoleServiceImpl implements RoleService {

    @Autowired
    private SysRoleMapper sysRoleMapper;

    @Autowired
    private SysPermissionMapper sysPermissionMapper;

    @Override
    public List<RoleVO> listRoles() {
        List<SysRole> roles = sysRoleMapper.selectList(
                new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
        Map<Long, List<String>> permMap = new HashMap<>();
        for (Map<String, Object> row : sysRoleMapper.selectAllRolePermCodes()) {
            Long rid = ((Number) row.get("roleId")).longValue();
            String code = String.valueOf(row.get("permCode"));
            permMap.computeIfAbsent(rid, k -> new ArrayList<>()).add(code);
        }
        return roles.stream().map(r -> {
            RoleVO vo = new RoleVO();
            vo.setId(r.getId());
            vo.setRoleCode(r.getRoleCode());
            vo.setRoleName(r.getRoleName());
            vo.setRemark(r.getRemark());
            vo.setStatus(r.getStatus());
            vo.setCreateTime(r.getCreateTime());
            vo.setPermissions(permMap.getOrDefault(r.getId(), Collections.emptyList()));
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public List<SysPermission> listPermissions() {
        return sysPermissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                .orderByAsc(SysPermission::getSortOrder, SysPermission::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRole(RoleSaveDTO dto) {
        String code = dto.getRoleCode().trim().toUpperCase();
        Long count = sysRoleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, code));
        if (count != null && count > 0) {
            throw new BusinessException(400, "角色编码已存在：" + code);
        }
        SysRole role = new SysRole();
        role.setRoleCode(code);
        role.setRoleName(dto.getRoleName().trim());
        role.setRemark(dto.getRemark());
        role.setStatus(1);
        sysRoleMapper.insert(role);
        return role.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignPermissions(Long roleId, List<Long> permissionIds) {
        SysRole role = sysRoleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(404, "角色不存在，ID：" + roleId);
        }
        List<Long> distinctIds = permissionIds == null
                ? Collections.emptyList()
                : permissionIds.stream().distinct().collect(Collectors.toList());
        if (!distinctIds.isEmpty()) {
            Long validCount = sysPermissionMapper.selectCount(new LambdaQueryWrapper<SysPermission>()
                    .in(SysPermission::getId, distinctIds));
            if (validCount == null || validCount.intValue() != distinctIds.size()) {
                throw new BusinessException(400, "包含不存在的权限 ID");
            }
        }
        sysRoleMapper.deleteRolePermissions(roleId);
        for (Long pid : distinctIds) {
            sysRoleMapper.insertRolePermission(roleId, pid);
        }
    }
}
