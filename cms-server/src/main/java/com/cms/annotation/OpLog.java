package com.cms.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作审计日志注解：标注在 Controller 关键写操作上，由 OpLogAspect 自动落库至 sys_operation_log。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OpLog {

    /** 业务模块名称，如 AUTH / USER / ROLE / CATEGORY / ARTICLE */
    String module();

    /** 操作描述，如 新增文章 / 审核文章 / 批量发布文章 */
    String action();
}
