package com.cms.interceptor;

import com.cms.common.Result;
import com.cms.common.SecurityContext;
import com.cms.vo.LoginUserVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.log4j.Logger;
import org.springframework.web.servlet.HandlerInterceptor;

/** 登录会话拦截器：校验 401 身份并将登录用户写入 SecurityContext 供后续 AOP 权限校验与审计填充使用 */
public class LoginInterceptor implements HandlerInterceptor {

    public static final String SESSION_USER_KEY = "cmsLoginUser";

    private static final Logger log = Logger.getLogger(LoginInterceptor.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            return true;
        }
        HttpSession session = req.getSession(false);
        Object user = session == null ? null : session.getAttribute(SESSION_USER_KEY);
        if (!(user instanceof LoginUserVO loginUser)) {
            log.warn("拦截未登录请求：" + req.getMethod() + " " + req.getRequestURI());
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write(MAPPER.writeValueAsString(
                    Result.fail(401, "未登录或登录已过期，请先登录")));
            return false;
        }
        SecurityContext.set(loginUser);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp,
                                Object handler, Exception ex) {
        SecurityContext.clear();
    }
}
