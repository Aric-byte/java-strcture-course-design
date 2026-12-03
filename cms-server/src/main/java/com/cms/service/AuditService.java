package com.cms.service;

import com.cms.entity.CmsAuditRecord;

import java.util.List;

/**
 * 审核流转记录服务。
 *
 * <p>调用时机：文章状态发生变更的**同一次事务内**（提交审核、初审、终审、下架），
 * 这样「状态改了但记录没写」这种数据不一致不会发生。</p>
 */
public interface AuditService {

    /**
     * 记录一次状态流转。
     *
     * @param articleId  文章ID
     * @param action     动作标识，见 {@link com.cms.common.AuditActions}
     * @param fromStatus 流转前状态
     * @param toStatus   流转后状态
     * @param remark     审核意见/驳回原因，可为空
     */
    void record(Long articleId, String action, Integer fromStatus, Integer toStatus, String remark);

    /** 查询某篇文章的全部流转记录（按时间倒序） */
    List<CmsAuditRecord> listByArticle(Long articleId);
}
