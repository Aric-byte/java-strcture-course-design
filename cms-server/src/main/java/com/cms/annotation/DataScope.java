package com.cms.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据权限标记注解。
 *
 * <p>标在 <b>Mapper 接口方法</b>上，由 MyBatis-Plus 的 {@code DataPermissionInterceptor}
 * 在解析 SQL 时回调 {@code CmsDataPermissionHandler}，按当前登录用户的角色自动追加过滤条件：</p>
 * <ul>
 *   <li>ADMIN / AUDITOR：不加条件，可看全量数据；</li>
 *   <li>EDITOR：追加 {@code AND 别名.用户列 = 当前用户ID}，只见自己的数据；</li>
 *   <li>没有登录上下文（内部调用、单元测试）：不加条件，避免误伤定时任务等内部查询。</li>
 * </ul>
 *
 * <p>为什么不直接把 {@code author_id = ?} 写进 XML？因为那样是「硬编码单角色」，
 * 一旦新增角色或规则变化就要改 SQL；用拦截器把「谁能看多少」收敛到一处，
 * 新增查询只要加注解即可，也避免拼接字符串带来的注入风险。</p>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataScope {

    /** 表别名：与对应 XML 里给主表起的别名保持一致（默认 a） */
    String tableAlias() default "a";

    /** 作为数据归属的用户列：默认 author_id（文章作者） */
    String userColumn() default "author_id";

    /** 开关：设 false 可临时关闭该查询的数据权限（例如后台统计） */
    boolean enable() default true;
}
