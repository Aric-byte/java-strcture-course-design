package com.cms.common;

/**
 * 角色编码常量。
 *
 * <p>与 sys_role.role_code 一一对应。数据权限、审核流里多处按角色判断，
 * 集中在这里避免字符串散落导致写错（例如把 "AUDITOR" 写成 "AUDIT"）。</p>
 */
public final class RoleCodes {

    /** 系统管理员：全量数据可见，可初审 + 终审 */
    public static final String ADMIN = "ADMIN";

    /** 内容编辑：只看自己创建的文章，可写、可提交审核 */
    public static final String EDITOR = "EDITOR";

    /** 内容审核员：全量数据可见，负责初审 */
    public static final String AUDITOR = "AUDITOR";

    private RoleCodes() {
    }
}
