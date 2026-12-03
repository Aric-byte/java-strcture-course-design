package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.vo.ArticleVO;

import java.util.List;

/** 文章管理与内容审核流服务接口 */
public interface ArticleService {

    IPage<ArticleVO> pageQuery(int page, int size, ArticleQueryDTO query);

    ArticleVO getDetail(Long id);

    Long create(ArticleSaveDTO dto);

    void update(Long id, ArticleSaveDTO dto);

    void submitAudit(Long id);

    void audit(Long id, ArticleAuditDTO dto);

    void offline(Long id);

    void delete(Long id);

    int batchPublish(List<Long> ids);

    int batchOffline(List<Long> ids);

    int batchDelete(List<Long> ids);
}
