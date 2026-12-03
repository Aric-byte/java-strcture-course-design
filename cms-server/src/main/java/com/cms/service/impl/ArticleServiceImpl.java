package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.common.ArticleStatus;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.entity.CmsArticle;
import com.cms.entity.CmsCategory;
import com.cms.mapper.CmsArticleMapper;
import com.cms.mapper.CmsCategoryMapper;
import com.cms.service.ArticleService;
import com.cms.util.XssUtil;
import com.cms.vo.ArticleVO;
import com.cms.vo.LoginUserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** 文章管理与状态审核流业务实现 */
@Service
public class ArticleServiceImpl implements ArticleService {

    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private CmsArticleMapper articleMapper;

    @Autowired
    private CmsCategoryMapper categoryMapper;

    @Override
    public IPage<ArticleVO> pageQuery(int page, int size, ArticleQueryDTO query) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于等于 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页条数必须在 1~" + MAX_PAGE_SIZE + " 之间");
        }
        ArticleQueryDTO q = query == null ? new ArticleQueryDTO() : query;
        checkOrderBy(q.getOrderBy());
        return articleMapper.selectArticlePage(new Page<>(page, size), q);
    }

    @Override
    public ArticleVO getDetail(Long id) {
        ArticleVO detail = articleMapper.selectArticleDetail(id);
        if (detail == null) {
            throw new BusinessException(404, "文章不存在，ID：" + id);
        }
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ArticleSaveDTO dto) {
        LoginUserVO current = requireLoginUser();
        requireActiveCategory(dto.getCategoryId());

        CmsArticle article = new CmsArticle();
        article.setTitle(XssUtil.clean(dto.getTitle()));
        article.setSummary(XssUtil.clean(dto.getSummary()));
        article.setContent(XssUtil.clean(dto.getContent()));
        article.setCategoryId(dto.getCategoryId());
        article.setAuthorId(current.getId());
        article.setStatus(ArticleStatus.DRAFT);
        article.setViewCount(0);
        articleMapper.insert(article);
        return article.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ArticleSaveDTO dto) {
        CmsArticle exist = requireExistingArticle(id);
        if (Integer.valueOf(ArticleStatus.PUBLISHED).equals(exist.getStatus())) {
            throw new BusinessException(400, "已发布文章不可直接修改，请先下架");
        }
        requireActiveCategory(dto.getCategoryId());

        exist.setTitle(XssUtil.clean(dto.getTitle()));
        exist.setSummary(XssUtil.clean(dto.getSummary()));
        exist.setContent(XssUtil.clean(dto.getContent()));
        exist.setCategoryId(dto.getCategoryId());
        if (Integer.valueOf(ArticleStatus.REJECTED).equals(exist.getStatus())
                || Integer.valueOf(ArticleStatus.OFFLINE).equals(exist.getStatus())) {
            exist.setStatus(ArticleStatus.DRAFT);
        }
        articleMapper.updateById(exist);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitAudit(Long id) {
        CmsArticle exist = requireExistingArticle(id);
        int st = exist.getStatus() == null ? -1 : exist.getStatus();
        if (st != ArticleStatus.DRAFT && st != ArticleStatus.REJECTED) {
            throw new BusinessException(400, "仅草稿或已驳回状态的文章允许提交审核");
        }
        exist.setStatus(ArticleStatus.PENDING);
        exist.setAuditRemark(null);
        articleMapper.updateById(exist);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, ArticleAuditDTO dto) {
        LoginUserVO auditor = requireLoginUser();
        CmsArticle exist = requireExistingArticle(id);
        if (!Integer.valueOf(ArticleStatus.PENDING).equals(exist.getStatus())) {
            throw new BusinessException(400, "仅待审核状态的文章允许执行审核操作");
        }
        exist.setAuditorId(auditor.getId());
        if (Boolean.TRUE.equals(dto.getApproved())) {
            exist.setStatus(ArticleStatus.PUBLISHED);
            exist.setPublishTime(LocalDateTime.now());
            exist.setAuditRemark(StringUtils.isBlank(dto.getRemark()) ? "审核通过" : dto.getRemark().trim());
        } else {
            if (StringUtils.isBlank(dto.getRemark())) {
                throw new BusinessException(400, "审核驳回时必须填写驳回原因");
            }
            exist.setStatus(ArticleStatus.REJECTED);
            exist.setAuditRemark(dto.getRemark().trim());
        }
        articleMapper.updateById(exist);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offline(Long id) {
        CmsArticle exist = requireExistingArticle(id);
        if (!Integer.valueOf(ArticleStatus.PUBLISHED).equals(exist.getStatus())) {
            throw new BusinessException(400, "仅已发布状态的文章允许下架");
        }
        exist.setStatus(ArticleStatus.OFFLINE);
        articleMapper.updateById(exist);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireExistingArticle(id);
        articleMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchPublish(List<Long> ids) {
        LoginUserVO operator = requireLoginUser();
        List<Long> distinctIds = requireNonEmptyIds(ids);
        List<CmsArticle> articles = articleMapper.selectBatchIds(distinctIds);
        if (articles.size() != distinctIds.size()) {
            throw new BusinessException(404, "部分文章不存在，无法执行批量发布");
        }
        LocalDateTime now = LocalDateTime.now();
        for (CmsArticle a : articles) {
            int st = a.getStatus() == null ? -1 : a.getStatus();
            if (st != ArticleStatus.PENDING && st != ArticleStatus.OFFLINE) {
                throw new BusinessException(400, "文章【" + a.getTitle() + "】当前状态不允许批量发布（仅待审核或已下架状态可发布）");
            }
            a.setStatus(ArticleStatus.PUBLISHED);
            a.setAuditorId(operator.getId());
            a.setPublishTime(now);
            a.setAuditRemark("批量发布");
            articleMapper.updateById(a);
        }
        return articles.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchOffline(List<Long> ids) {
        List<Long> distinctIds = requireNonEmptyIds(ids);
        List<CmsArticle> articles = articleMapper.selectBatchIds(distinctIds);
        if (articles.size() != distinctIds.size()) {
            throw new BusinessException(404, "部分文章不存在，无法执行批量下架");
        }
        for (CmsArticle a : articles) {
            if (!Integer.valueOf(ArticleStatus.PUBLISHED).equals(a.getStatus())) {
                throw new BusinessException(400, "文章【" + a.getTitle() + "】未处于已发布状态，无法下架");
            }
            a.setStatus(ArticleStatus.OFFLINE);
            articleMapper.updateById(a);
        }
        return articles.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(List<Long> ids) {
        List<Long> distinctIds = requireNonEmptyIds(ids);
        Long exist = articleMapper.selectCount(new LambdaQueryWrapper<CmsArticle>()
                .in(CmsArticle::getId, distinctIds));
        if (exist == null || exist == 0) {
            throw new BusinessException(404, "所选文章均不存在，未删除任何数据");
        }
        return articleMapper.deleteBatchIds(distinctIds);
    }

    private List<Long> requireNonEmptyIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(400, "请至少选择一篇文章");
        }
        return ids.stream().distinct().collect(Collectors.toList());
    }

    private void checkOrderBy(String orderBy) {
        if (StringUtils.isBlank(orderBy)) {
            return;
        }
        switch (orderBy.trim()) {
            case "id_desc":
            case "publishTime_desc":
            case "viewCount_desc":
            case "createTime_asc":
                return;
            default:
                throw new BusinessException(400, "不支持的排序方式：" + orderBy
                        + "，可选值：id_desc、publishTime_desc、viewCount_desc、createTime_asc");
        }
    }

    private LoginUserVO requireLoginUser() {
        LoginUserVO user = SecurityContext.get();
        if (user == null || user.getId() == null) {
            throw new BusinessException(401, "未登录或登录已过期，请先登录");
        }
        return user;
    }

    private CmsArticle requireExistingArticle(Long id) {
        CmsArticle article = articleMapper.selectById(id);
        if (article == null) {
            throw new BusinessException(404, "文章不存在，ID：" + id);
        }
        return article;
    }

    private void requireActiveCategory(Long categoryId) {
        CmsCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException(400, "所属分类不存在，ID：" + categoryId);
        }
        if (category.getStatus() == null || category.getStatus() != 1) {
            throw new BusinessException(400, "所属分类已停用，无法发布到该分类");
        }
    }
}
