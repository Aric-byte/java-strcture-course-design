package com.cms.aspect;

import com.cms.annotation.RequirePerm;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.vo.LoginUserVO;
import org.apache.log4j.Logger;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

/**
 * 基于 Spring AOP 的细粒度接口权限校验切面。
 *
 * <p>配合 {@link RequirePerm} 注解使用：先校验登录态（401），再校验当前用户权限集合（403）。</p>
 */
@Aspect
@Component
public class PermissionAspect {

    private static final Logger log = Logger.getLogger(PermissionAspect.class);

    @Before("@annotation(com.cms.annotation.RequirePerm) || @within(com.cms.annotation.RequirePerm)")
    public void checkPermission(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();

        RequirePerm requirePerm = method.getAnnotation(RequirePerm.class);
        if (requirePerm == null) {
            requirePerm = joinPoint.getTarget().getClass().getAnnotation(RequirePerm.class);
        }
        if (requirePerm == null || requirePerm.value().length == 0) {
            return;
        }

        LoginUserVO currentUser = SecurityContext.get();
        if (currentUser == null) {
            throw new BusinessException(401, "未登录或登录已过期，请先登录");
        }

        Set<String> owned = currentUser.getPermissions() == null
                ? Collections.emptySet() : currentUser.getPermissions();
        String[] required = requirePerm.value();

        boolean passed;
        if (requirePerm.requireAll()) {
            passed = Arrays.stream(required).allMatch(owned::contains);
        } else {
            passed = Arrays.stream(required).anyMatch(owned::contains);
        }

        if (!passed) {
            log.warn("权限校验拒绝：user=" + currentUser.getUsername()
                    + ", method=" + signature.toShortString()
                    + ", required=" + Arrays.toString(required));
            throw new BusinessException(403, "无操作权限，需要权限：" + String.join(",", required));
        }
    }
}
