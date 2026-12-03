package com.cms.common;

/**
 * 审核流转动作常量（cms_audit_record.action 的取值）。
 *
 * <p>集中定义避免各层手写字符串：写错一个字母不会报错，但审计数据就脏了。</p>
 */
public final class AuditActions {

    /** 作者提交审核：草稿/已驳回 -> 待审核 */
    public static final String SUBMIT = "SUBMIT";

    /** 初审通过：待审核 -> 初审通过·待终审 */
    public static final String FIRST_PASS = "FIRST_PASS";

    /** 初审驳回：待审核 -> 已驳回 */
    public static final String FIRST_REJECT = "FIRST_REJECT";

    /** 终审通过：初审通过·待终审 -> 已发布 */
    public static final String FINAL_PASS = "FINAL_PASS";

    /** 终审驳回：初审通过·待终审 -> 已驳回 */
    public static final String FINAL_REJECT = "FINAL_REJECT";

    /** v1.0 兼容接口的审核通过（一级审核，直接发布） */
    public static final String AUDIT_PASS = "AUDIT_PASS";

    /** v1.0 兼容接口的审核驳回（一级审核） */
    public static final String AUDIT_REJECT = "AUDIT_REJECT";

    /** 管理员下架：已发布 -> 已下架 */
    public static final String OFFLINE = "OFFLINE";

    private AuditActions() {
    }
}
