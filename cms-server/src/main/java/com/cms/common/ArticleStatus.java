package com.cms.common;

/**
 * 文章审核与发布状态常量。
 *
 * <p>状态流转（两级审核）：</p>
 * <pre>
 *   DRAFT(0) --submit--&gt; PENDING(1)
 *   PENDING(1) --firstAudit 通过--&gt; FINAL_PENDING(5) --finalAudit 通过--&gt; PUBLISHED(2)
 *   PENDING(1) --firstAudit 驳回--&gt; REJECTED(3)
 *   FINAL_PENDING(5) --finalAudit 驳回--&gt; REJECTED(3)
 *   REJECTED(3) --作者修改后重新 submit--&gt; PENDING(1)
 *   PUBLISHED(2) --offline--&gt; OFFLINE(4)
 * </pre>
 *
 * <p>说明：驳回统一回 {@link #REJECTED}，通过审核记录区分是初审驳回还是终审驳回，
 * 避免状态码过多导致前端展示与统计复杂。</p>
 */
public final class ArticleStatus {

    /** 草稿：作者可编辑 */
    public static final int DRAFT = 0;

    /** 待审核：等待初审 */
    public static final int PENDING = 1;

    /** 已发布：对读者可见 */
    public static final int PUBLISHED = 2;

    /** 已驳回：初审或终审未通过，作者可修改后重新提交 */
    public static final int REJECTED = 3;

    /** 已下架：原本已发布，被管理员下架 */
    public static final int OFFLINE = 4;

    /** 初审通过、待终审：本版本新增状态，仅两级审核流程使用 */
    public static final int FINAL_PENDING = 5;

    private ArticleStatus() {
    }

    /** 状态码转中文描述，用于审核记录与文档展示；未知状态返回「未知」 */
    public static String textOf(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case DRAFT:
                return "草稿";
            case PENDING:
                return "待审核";
            case PUBLISHED:
                return "已发布";
            case REJECTED:
                return "已驳回";
            case OFFLINE:
                return "已下架";
            case FINAL_PENDING:
                return "初审通过·待终审";
            default:
                return "未知";
        }
    }
}
