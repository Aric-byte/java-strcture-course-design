package com.cms.aspect;

import com.cms.annotation.OpLog;
import com.cms.common.SecurityContext;
import com.cms.entity.SysOperationLog;
import com.cms.service.OperationLogService;
import com.cms.vo.LoginUserVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.log4j.Logger;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 操作审计日志切面：拦截标注了 @OpLog 的 Controller 方法，
 * 记录操作人、模块、动作、脱敏参数、耗时与执行结果并落库到 sys_operation_log。
 */
@Aspect
@Component
public class OpLogAspect {

    private static final Logger log = Logger.getLogger(OpLogAspect.class);
    private static final int MAX_PARAM_LEN = 1000;
    private static final int MAX_ERR_LEN = 500;
    private static final Pattern PASSWORD_JSON_PATTERN = Pattern.compile(
            "\"(password|passwordHash|oldPassword|newPassword)\"\\s*:\\s*\"[^\"]*\"",
            Pattern.CASE_INSENSITIVE);

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);

    @Autowired
    private OperationLogService operationLogService;

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint pjp, OpLog opLog) throws Throwable {
        long start = System.currentTimeMillis();
        SysOperationLog record = new SysOperationLog();
        record.setModule(opLog.module());
        record.setAction(opLog.action());
        record.setCreateTime(LocalDateTime.now());

        LoginUserVO user = SecurityContext.get();
        if (user != null) {
            record.setOperatorId(user.getId());
            record.setOperatorName(user.getUsername());
        } else {
            record.setOperatorName("anonymous");
        }

        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null && attrs.getRequest() != null) {
            HttpServletRequest req = attrs.getRequest();
            record.setRequestMethod(req.getMethod());
            record.setRequestUri(req.getRequestURI());
        } else {
            record.setRequestMethod("INTERNAL");
            record.setRequestUri(pjp.getSignature().toShortString());
        }
        record.setRequestParams(serializeAndMask(pjp.getArgs()));

        try {
            Object ret = pjp.proceed();
            record.setSuccess(1);
            return ret;
        } catch (Throwable ex) {
            record.setSuccess(0);
            record.setErrorMsg(truncate(ex.getMessage(), MAX_ERR_LEN));
            throw ex;
        } finally {
            record.setCostMs((int) (System.currentTimeMillis() - start));
            try {
                operationLogService.saveLog(record);
            } catch (Exception saveEx) {
                log.error("操作日志落库失败：" + saveEx.getMessage(), saveEx);
            }
        }
    }

    private String serializeAndMask(Object[] args) {
        if (args == null || args.length == 0) {
            return "[]";
        }
        List<Object> filtered = new ArrayList<>();
        for (Object arg : args) {
            if (arg instanceof HttpServletRequest || arg instanceof HttpServletResponse || arg instanceof HttpSession) {
                continue;
            }
            filtered.add(arg);
        }
        try {
            String json = MAPPER.writeValueAsString(filtered);
            String masked = PASSWORD_JSON_PATTERN.matcher(json).replaceAll("\"$1\":\"******\"");
            return truncate(masked, MAX_PARAM_LEN);
        } catch (Exception e) {
            return "[unserializable]";
        }
    }

    private String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 3) + "...";
    }
}
