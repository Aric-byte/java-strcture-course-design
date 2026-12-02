package com.lab.stu.aspect;

import org.apache.log4j.Logger;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * 请求日志切面：环绕通知记录 Controller 的入参、耗时与异常。
 *
 * <p>与拦截器的区别：切面基于 Spring AOP 代理，工作在方法调用层面，
 * 可以获取方法签名与返回值，适合做统一的日志与耗时统计。</p>
 */
@Aspect
@Component
public class WebLogAspect {

    private static final Logger log = Logger.getLogger(WebLogAspect.class);

    /**
     * 慢请求阈值（毫秒）。默认 500ms，可用 JVM 参数 -Dstu.slow.ms=100 临时调低，
     * 便于在实验/压测时验证告警逻辑确实生效。
     */
    private static final long SLOW_MS = Long.getLong("stu.slow.ms", 500L);

    @Pointcut("execution(* com.lab.stu.controller..*(..))")
    public void pt() {
    }

    @Around("pt()")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();
        String method = pjp.getSignature().toShortString();
        log.info("[REQ] " + method + " 参数：" + Arrays.toString(pjp.getArgs()));
        try {
            Object result = pjp.proceed();
            long cost = System.currentTimeMillis() - start;
            if (cost >= SLOW_MS) {
                // 慢请求单独用 WARN，便于日志检索与告警规则匹配（[SLOW] 关键字）
                log.warn("[SLOW] " + method + " 耗时 " + cost + "ms，超过阈值 " + SLOW_MS + "ms");
            } else {
                log.info("[RESP] " + method + " 耗时：" + cost + "ms");
            }
            return result;
        } catch (Throwable t) {
            long cost = System.currentTimeMillis() - start;
            log.error("[ERR] " + method + " 异常：" + t.getMessage() + "，耗时：" + cost + "ms");
            throw t;
        }
    }
}
