package com.lab.stu.controller;

import com.lab.stu.common.BusinessException;
import com.lab.stu.common.Result;
import org.apache.log4j.Logger;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

/**
 * 登录接口：用于演示会话与登录拦截器。
 *
 * <p>实验环境使用内存中的固定账号（admin / 123456），
 * 生产环境应改为查库 + 密码加盐哈希校验。</p>
 */
@RestController
public class LoginController {

    private static final Logger log = Logger.getLogger(LoginController.class);

    /** 登录：成功后把用户信息写入 Session */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body,
                                             HttpSession session) {
        String username = body.get("username");
        String password = body.get("password");
        if (!"admin".equals(username) || !"123456".equals(password)) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        Map<String, Object> user = new HashMap<>();
        user.put("username", username);
        user.put("role", "ADMIN");
        session.setAttribute("loginUser", user);
        log.info("用户登录成功：" + username + "，sessionId=" + session.getId());
        return Result.ok("登录成功", user);
    }

    /** 退出登录 */
    @PostMapping("/logout")
    public Result<Void> logout(HttpSession session) {
        session.invalidate();
        return Result.ok("已退出登录", null);
    }

    /** 当前登录用户（未登录时由拦截器返回 401） */
    @GetMapping("/me")
    public Result<Object> me(HttpSession session) {
        return Result.ok(session.getAttribute("loginUser"));
    }
}
