package com.lab.stu.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.stu.common.Result;
import org.apache.log4j.Logger;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 登录拦截器：校验 Session 中的 loginUser，未登录直接返回 401 JSON。
 *
 * <p>拦截器工作在 DispatcherServlet 之后、Handler 之前，
 * 因此可以直接读取 HandlerMapping 的匹配结果，适合做权限与登录校验。</p>
 */
public class LoginInterceptor implements HandlerInterceptor {

    private static final Logger log = Logger.getLogger(LoginInterceptor.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp,
                            Object handler) throws Exception {
        // 预检请求直接放行，否则跨域调试时浏览器拿不到响应头
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            return true;
        }
        HttpSession session = req.getSession(false);
        Object user = session == null ? null : session.getAttribute("loginUser");
        if (user == null) {
            log.warn("拦截未登录请求：" + req.getMethod() + " " + req.getRequestURI());
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);        // HTTP 401
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write(MAPPER.writeValueAsString(
                    Result.fail(401, "未登录或登录已过期，请先登录")));
            return false;
        }
        return true;
    }
}
