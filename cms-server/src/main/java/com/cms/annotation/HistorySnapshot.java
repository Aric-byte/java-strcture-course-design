package com.cms.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记在 Service 方法上：方法执行前自动把当前文章保存为一条历史快照。
 *
 * <p>切面位于根容器（{@code HistorySnapshotAspect}），与事务模板配合，
 * 保证「快照 + 业务更新」要么一起提交，要么一起回滚。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface HistorySnapshot {

    /** 变更原因，写入 cms_article_history.change_reason */
    String reason() default "编辑更新";
}
