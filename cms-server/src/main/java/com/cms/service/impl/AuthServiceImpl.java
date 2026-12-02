package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cms.common.BusinessException;
import com.cms.dto.LoginDTO;
import com.cms.dto.RegisterDTO;
import com.cms.entity.SysUser;
import com.cms.mapper.SysUserMapper;
import com.cms.service.AuthService;
import com.cms.util.PasswordUtil;
import com.cms.vo.LoginUserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;

/** 认证业务实现：注册、登录、PBKDF2 密码校验及 RBAC 角色/权限装配 */
@Service
public class AuthServiceImpl implements AuthService {

    /** 默认注册角色 ID：2 = EDITOR（内容编辑） */
    private static final Long DEFAULT_EDITOR_ROLE_ID = 2L;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long register(RegisterDTO dto) {
        Long count = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (count != null && count > 0) {
            throw new BusinessException(400, "用户名已存在：" + dto.getUsername());
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPasswordHash(PasswordUtil.hash(dto.getPassword()));
        user.setNickname(dto.getNickname());
        user.setEmail(dto.getEmail());
        user.setStatus(1);
        sysUserMapper.insert(user);
        sysUserMapper.insertUserRole(user.getId(), DEFAULT_EDITOR_ROLE_ID);
        return user.getId();
    }

    @Override
    public LoginUserVO login(LoginDTO dto) {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (user == null || !PasswordUtil.matches(dto.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        }

        LoginUserVO vo = new LoginUserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setRoles(new LinkedHashSet<>(sysUserMapper.selectRoleCodesByUserId(user.getId())));
        vo.setPermissions(new LinkedHashSet<>(sysUserMapper.selectPermCodesByUserId(user.getId())));
        return vo;
    }
}
