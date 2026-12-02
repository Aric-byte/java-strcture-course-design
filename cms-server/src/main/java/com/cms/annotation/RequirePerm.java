package com.cms.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口细粒度权限注解：标记在 Controller 方法或类上，由 PermissionAspect 通过 Spring AOP 校验。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePerm {

    /** 所需权限码，如 "cms:article:audit" 或 {"sys:user:list", "sys:user:manage"} */
    String[] value();

    /** 多权限码校验模式：true 表示全部满足（AND），false 表示满足任意一个（OR） */
    boolean requireAll() default true;
}
