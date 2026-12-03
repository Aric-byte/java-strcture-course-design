package com.cms.controller;

import com.cms.annotation.OpLog;
import com.cms.common.Result;
import com.cms.dto.LoginDTO;
import com.cms.dto.RegisterDTO;
import com.cms.interceptor.LoginInterceptor;
import com.cms.service.AuthService;
import com.cms.vo.LoginUserVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 认证接口：注册、登录、退出与当前登录用户查询 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/register")
    @OpLog(module = "AUTH", action = "用户注册")
    public Result<Long> register(@RequestBody @Valid RegisterDTO dto) {
        Long userId = authService.register(dto);
        return Result.ok("注册成功", userId);
    }

    @PostMapping("/login")
    @OpLog(module = "AUTH", action = "用户登录")
    public Result<LoginUserVO> login(@RequestBody @Valid LoginDTO dto, HttpSession session) {
        LoginUserVO user = authService.login(dto);
        session.setAttribute(LoginInterceptor.SESSION_USER_KEY, user);
        return Result.ok("登录成功", user);
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpSession session) {
        session.invalidate();
        return Result.ok("已退出登录", null);
    }

    @GetMapping("/me")
    public Result<Object> me(HttpSession session) {
        return Result.ok(session.getAttribute(LoginInterceptor.SESSION_USER_KEY));
    }
}
