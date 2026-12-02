package com.cms.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 为角色分配权限点请求 */
public class RolePermAssignDTO {

    @NotNull(message = "权限 ID 列表不能为空")
    private List<Long> permissionIds;

    public List<Long> getPermissionIds() {
        return permissionIds;
    }

    public void setPermissionIds(List<Long> permissionIds) {
        this.permissionIds = permissionIds;
    }
}
