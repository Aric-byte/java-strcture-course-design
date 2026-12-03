package com.cms.controller;

import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.dto.RolePermAssignDTO;
import com.cms.dto.RoleSaveDTO;
import com.cms.entity.SysPermission;
import com.cms.service.RoleService;
import com.cms.vo.RoleVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 角色与权限管理接口（受 @RequirePerm AOP 细粒度权限保护） */
@RestController
@RequestMapping("/roles")
public class RoleController {

    @Autowired
    private RoleService roleService;

    @GetMapping
    @RequirePerm("sys:role:manage")
    public Result<List<RoleVO>> listRoles() {
        return Result.ok(roleService.listRoles());
    }

    @GetMapping("/permissions")
    @RequirePerm("sys:role:manage")
    public Result<List<SysPermission>> listPermissions() {
        return Result.ok(roleService.listPermissions());
    }

    @PostMapping
    @RequirePerm("sys:role:manage")
    @OpLog(module = "ROLE", action = "新增角色")
    public Result<Long> createRole(@RequestBody @Valid RoleSaveDTO dto) {
        return Result.ok("角色创建成功", roleService.createRole(dto));
    }

    @PutMapping("/{id}/permissions")
    @RequirePerm("sys:role:manage")
    @OpLog(module = "ROLE", action = "分配角色权限")
    public Result<Void> assignPermissions(@PathVariable Long id,
                                          @RequestBody @Valid RolePermAssignDTO dto) {
        roleService.assignPermissions(id, dto.getPermissionIds());
        return Result.ok("权限分配成功", null);
    }
}
