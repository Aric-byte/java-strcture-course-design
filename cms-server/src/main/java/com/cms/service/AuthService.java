package com.cms.service;

import com.cms.dto.LoginDTO;
import com.cms.dto.RegisterDTO;
import com.cms.vo.LoginUserVO;

/** 认证服务接口 */
public interface AuthService {

    /** 新用户注册（默认分配 EDITOR 角色），返回新建用户 ID */
    Long register(RegisterDTO dto);

    /** 用户登录并装配角色与细粒度权限集合 */
    LoginUserVO login(LoginDTO dto);
}
