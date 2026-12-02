package com.cms.common;

import com.cms.vo.LoginUserVO;

/**
 * 当前请求用户上下文（ThreadLocal）：
 * 由 LoginInterceptor 在请求进入时写入、完成后清理，供 AOP 权限切面与 MP 自动填充读取。
 */
public final class SecurityContext {

    private static final ThreadLocal<LoginUserVO> HOLDER = new ThreadLocal<>();

    private SecurityContext() {
    }

    public static void set(LoginUserVO user) {
        HOLDER.set(user);
    }

    public static LoginUserVO get() {
        return HOLDER.get();
    }

    public static String getCurrentUsername() {
        LoginUserVO user = HOLDER.get();
        return user != null && user.getUsername() != null ? user.getUsername() : "system";
    }

    public static void clear() {
        HOLDER.remove();
    }
}
