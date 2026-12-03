package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.entity.CmsAuditRecord;
import com.cms.vo.ArticleVO;

import java.util.List;

/** 文章管理与内容审核流服务接口 */
public interface ArticleService {

    IPage<ArticleVO> pageQuery(int page, int size, ArticleQueryDTO query);

    ArticleVO getDetail(Long id);

    Long create(ArticleSaveDTO dto);

    void update(Long id, ArticleSaveDTO dto);

    void submitAudit(Long id);

    /**
     * 一级审核（v1.0 接口，可直接发布）。
     *
     * <p>保留它是因为历史接口 {@code POST /articles/{id}/audit} 已经在用，
     * 改成两级后前端与回归用例都会受影响；两级流程请用 {@link #firstAudit} / {@link #finalAudit}。</p>
     */
    void audit(Long id, ArticleAuditDTO dto);

    /**
     * 初审：待审核 -> 初审通过·待终审，或 -> 已驳回（驳回必须填原因）。
     *
     * @return 流转后的状态值，便于前端直接提示
     */
    int firstAudit(Long id, ArticleAuditDTO dto);

    /**
     * 终审：初审通过·待终审 -> 已发布，或 -> 已驳回（驳回必须填原因）。
     *
     * @return 流转后的状态值
     */
    int finalAudit(Long id, ArticleAuditDTO dto);

    /** 查询某篇文章的审核流转记录（倒序） */
    List<CmsAuditRecord> listAuditRecords(Long id);

    void offline(Long id);

    void delete(Long id);

    int batchPublish(List<Long> ids);

    int batchOffline(List<Long> ids);

    int batchDelete(List<Long> ids);
}
