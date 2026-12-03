package com.cms.service;

import com.cms.entity.CmsArticleHistory;
import com.cms.vo.ArticleHistoryVO;

import java.util.List;

/** 文章历史版本快照与回滚服务 */
public interface ArticleHistoryService {

    /**
     * 保存当前文章状态为一条历史快照（版本号自动 +1）。
     * 必须在事务中调用，与业务更新同提交/同回滚。
     */
    void snapshot(Long articleId, String reason);

    /** 历史版本列表（不返回正文大字段） */
    List<ArticleHistoryVO> listByArticle(Long articleId);

    /** 查看某个历史版本的完整快照 */
    CmsArticleHistory detail(Long articleId, Long historyId);

    /** 回滚到指定历史版本；回滚前会先保存当前版本快照 */
    void rollback(Long articleId, Long historyId);
}
