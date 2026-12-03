package com.cms.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.dto.UserQueryDTO;
import com.cms.dto.UserRoleAssignDTO;
import com.cms.dto.UserStatusDTO;
import com.cms.service.UserService;
import com.cms.vo.UserVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 用户管理接口（受 @RequirePerm AOP 细粒度权限保护） */
@RestController
@RequestMapping("/users")
public class UserController {

    @Autowired
    private UserService userService;

    @GetMapping
    @RequirePerm("sys:user:list")
    public Result<IPage<UserVO>> page(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int size,
                                      UserQueryDTO query) {
        return Result.ok(userService.pageQuery(page, size, query));
    }

    @PutMapping("/{id}/status")
    @RequirePerm("sys:user:manage")
    @OpLog(module = "USER", action = "修改用户状态")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @RequestBody @Valid UserStatusDTO dto) {
        userService.updateStatus(id, dto.getStatus());
        return Result.ok("用户状态已更新", null);
    }

    @PutMapping("/{id}/roles")
    @RequirePerm("sys:user:manage")
    @OpLog(module = "USER", action = "分配用户角色")
    public Result<Void> assignRoles(@PathVariable Long id,
                                    @RequestBody @Valid UserRoleAssignDTO dto) {
        userService.assignRoles(id, dto.getRoleIds());
        return Result.ok("角色分配成功", null);
    }

    @DeleteMapping("/{id}")
    @RequirePerm("sys:user:manage")
    @OpLog(module = "USER", action = "逻辑删除用户")
    public Result<Void> delete(@PathVariable Long id) {
        userService.deleteUser(id);
        return Result.ok("用户已逻辑删除", null);
    }
}
