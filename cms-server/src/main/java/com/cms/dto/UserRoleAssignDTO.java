package com.cms.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** 为用户分配角色请求 */
public class UserRoleAssignDTO {

    @NotEmpty(message = "至少需要分配一个角色")
    private List<Long> roleIds;

    public List<Long> getRoleIds() {
        return roleIds;
    }

    public void setRoleIds(List<Long> roleIds) {
        this.roleIds = roleIds;
    }
}
