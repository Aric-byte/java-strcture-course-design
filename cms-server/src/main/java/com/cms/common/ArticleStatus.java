package com.cms.common;

/** 文章审核与发布状态常量 */
public final class ArticleStatus {

    public static final int DRAFT = 0;      // 草稿
    public static final int PENDING = 1;    // 待审核
    public static final int PUBLISHED = 2;  // 已发布
    public static final int REJECTED = 3;   // 已驳回
    public static final int OFFLINE = 4;    // 已下架

    private ArticleStatus() {
    }
}
