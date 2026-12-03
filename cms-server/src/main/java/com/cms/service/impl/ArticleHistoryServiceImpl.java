package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.entity.CmsArticle;
import com.cms.entity.CmsArticleExt;
import com.cms.entity.CmsArticleHistory;
import com.cms.mapper.CmsArticleExtMapper;
import com.cms.mapper.CmsArticleHistoryMapper;
import com.cms.mapper.CmsArticleMapper;
import com.cms.service.ArticleHistoryService;
import com.cms.vo.ArticleHistoryVO;
import com.cms.vo.LoginUserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** 文章历史版本快照与回滚实现 */
@Service
public class ArticleHistoryServiceImpl implements ArticleHistoryService {

    @Autowired
    private CmsArticleMapper articleMapper;

    @Autowired
    private CmsArticleExtMapper articleExtMapper;

    @Autowired
    private CmsArticleHistoryMapper historyMapper;

    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void snapshot(Long articleId, String reason) {
        CmsArticle article = articleMapper.selectById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在，ID：" + articleId);
        }
        CmsArticleExt ext = articleExtMapper.selectById(articleId);
        Integer maxVersion = historyMapper.selectMaxVersion(articleId);
        int nextVersion = (maxVersion == null ? 0 : maxVersion) + 1;

        CmsArticleHistory history = new CmsArticleHistory();
        history.setArticleId(articleId);
        history.setVersion(nextVersion);
        history.setTitleSnapshot(article.getTitle());
        history.setSummarySnapshot(article.getSummary());
        history.setContentSnapshot(ext != null ? ext.getContentHtml() : article.getContent());
        history.setChangeReason(reason == null || reason.trim().isEmpty() ? "编辑更新" : reason.trim());

        LoginUserVO operator = SecurityContext.get();
        if (operator != null) {
            history.setOperatorId(operator.getId());
            history.setOperatorName(operator.getUsername());
        } else {
            history.setOperatorName("system");
        }
        historyMapper.insert(history);
    }

    @Override
    public List<ArticleHistoryVO> listByArticle(Long articleId) {
        requireArticle(articleId);
        // 显式列名：列表不返回 content_snapshot
        QueryWrapper<CmsArticleHistory> wrapper = new QueryWrapper<>();
        wrapper.select("id", "article_id", "version", "title_snapshot", "summary_snapshot",
                        "operator_id", "operator_name", "change_reason", "create_time")
                .eq("article_id", articleId)
                .orderByDesc("version");
        List<CmsArticleHistory> records = historyMapper.selectList(wrapper);
        List<ArticleHistoryVO> result = new ArrayList<>(records.size());
        for (CmsArticleHistory record : records) {
            ArticleHistoryVO vo = new ArticleHistoryVO();
            vo.setId(record.getId());
            vo.setArticleId(record.getArticleId());
            vo.setVersion(record.getVersion());
            vo.setTitleSnapshot(record.getTitleSnapshot());
            vo.setSummarySnapshot(record.getSummarySnapshot());
            vo.setOperatorId(record.getOperatorId());
            vo.setOperatorName(record.getOperatorName());
            vo.setChangeReason(record.getChangeReason());
            vo.setCreateTime(record.getCreateTime());
            result.add(vo);
        }
        return result;
    }

    @Override
    public CmsArticleHistory detail(Long articleId, Long historyId) {
        CmsArticleHistory history = historyMapper.selectById(historyId);
        if (history == null || !articleId.equals(history.getArticleId())) {
            throw new BusinessException(404, "历史版本不存在，ID：" + historyId);
        }
        return history;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rollback(Long articleId, Long historyId) {
        CmsArticle article = requireArticle(articleId);
        CmsArticleHistory history = detail(articleId, historyId);

        // 回滚前先保存当前版本，防止误操作把当前内容丢掉
        snapshot(articleId, "回滚前自动快照");

        String content = history.getContentSnapshot() == null ? "" : history.getContentSnapshot();
        article.setTitle(history.getTitleSnapshot());
        article.setSummary(history.getSummarySnapshot());
        article.setContent(content);
        articleMapper.updateById(article);

        CmsArticleExt ext = articleExtMapper.selectById(articleId);
        if (ext == null) {
            ext = new CmsArticleExt();
            ext.setArticleId(articleId);
            ext.setContentHtml(content);
            articleExtMapper.insert(ext);
        } else {
            ext.setContentHtml(content);
            articleExtMapper.updateById(ext);
        }
    }

    private CmsArticle requireArticle(Long articleId) {
        CmsArticle article = articleMapper.selectById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在，ID：" + articleId);
        }
        return article;
    }
}
