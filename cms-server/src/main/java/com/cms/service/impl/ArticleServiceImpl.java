package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.common.ArticleStatus;
import com.cms.common.AuditActions;
import com.cms.common.BusinessException;
import com.cms.common.RoleCodes;
import com.cms.common.SecurityContext;
import com.cms.dto.ArticleAuditDTO;
import com.cms.dto.ArticleQueryDTO;
import com.cms.dto.ArticleSaveDTO;
import com.cms.entity.CmsArticle;
import com.cms.entity.CmsAuditRecord;
import com.cms.entity.CmsCategory;
import com.cms.mapper.CmsArticleMapper;
import com.cms.mapper.CmsCategoryMapper;
import com.cms.service.ArticleService;
import com.cms.service.AuditService;
import com.cms.util.XssUtil;
import com.cms.vo.ArticleVO;
import com.cms.vo.LoginUserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 文章管理与状态审核流业务实现。
 *
 * <p>两级审核的状态机（数字见 {@link ArticleStatus}）：</p>
 * <pre>
 *   DRAFT(0) ──submit──> PENDING(1) ──firstPass──> FINAL_PENDING(5) ──finalPass──> PUBLISHED(2)
 *      ^                     │                             │
 *      │                     └──firstReject──┐   ┌──finalReject──┘
 *      └──────update────────── REJECTED(3) &lt;─┴──┘
 * </pre>
 *
 * <p>两条工程约束：</p>
 * <ol>
 *   <li>所有状态变更都走 {@code updateStatusWithCas}（WHERE 带前置状态），
 *       影响行数为 0 说明状态已被别人改过，统一抛 409，避免「两人都审核成功」；</li>
 *   <li>状态变更与流转记录写在同一事务里（{@link AuditService#record}），
 *       任何一步失败整体回滚，不会出现「状态变了但没留下审计记录」。</li>
 * </ol>
 */
@Service
public class ArticleServiceImpl implements ArticleService {

    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private CmsArticleMapper articleMapper;

    @Autowired
    private CmsCategoryMapper categoryMapper;

    @Autowired
    private AuditService auditService;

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

        // 双保险：即使数据权限拦截器因某种原因没生效（比如换了数据源/关掉了插件），
        // 编辑角色也只能查到自己名下的文章，而不是看到全站草稿。
        LoginUserVO current = SecurityContext.get();
        if (isEditorOnly(current) && q.getAuthorId() == null) {
            q.setAuthorId(current.getId());
        }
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
        int from = exist.getStatus() == null ? -1 : exist.getStatus();
        if (from != ArticleStatus.DRAFT && from != ArticleStatus.REJECTED) {
            throw new BusinessException(400, "仅草稿或已驳回状态的文章允许提交审核");
        }
        // 提交时把上一轮的驳回意见清空（空串即清空），否则作者会看到过期的驳回原因
        transition(id, from, ArticleStatus.PENDING, null, "", null);
        auditService.record(id, AuditActions.SUBMIT, from, ArticleStatus.PENDING, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, ArticleAuditDTO dto) {
        LoginUserVO auditor = requireLoginUser();
        CmsArticle exist = requireExistingArticle(id);
        if (!Integer.valueOf(ArticleStatus.PENDING).equals(exist.getStatus())) {
            throw new BusinessException(400, "仅待审核状态的文章允许执行审核操作");
        }
        boolean approved = Boolean.TRUE.equals(dto.getApproved());
        String remark = approved
                ? (StringUtils.isBlank(dto.getRemark()) ? "审核通过" : dto.getRemark().trim())
                : requireRejectRemark(dto);
        int to = approved ? ArticleStatus.PUBLISHED : ArticleStatus.REJECTED;
        transition(id, ArticleStatus.PENDING, to, auditor.getId(), remark,
                approved ? LocalDateTime.now() : null);
        auditService.record(id, approved ? AuditActions.AUDIT_PASS : AuditActions.AUDIT_REJECT,
                ArticleStatus.PENDING, to, remark);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int firstAudit(Long id, ArticleAuditDTO dto) {
        LoginUserVO auditor = requireLoginUser();
        CmsArticle exist = requireExistingArticle(id);
        if (!Integer.valueOf(ArticleStatus.PENDING).equals(exist.getStatus())) {
            throw new BusinessException(400, "仅待审核状态的文章允许执行初审操作");
        }
        boolean approved = Boolean.TRUE.equals(dto.getApproved());
        String remark = approved
                ? (StringUtils.isBlank(dto.getRemark()) ? "初审通过" : dto.getRemark().trim())
                : requireRejectRemark(dto);
        // 初审通过只是「过关」，并不发布，所以 publishTime 传 null
        int to = approved ? ArticleStatus.FINAL_PENDING : ArticleStatus.REJECTED;
        transition(id, ArticleStatus.PENDING, to, auditor.getId(), remark, null);
        auditService.record(id, approved ? AuditActions.FIRST_PASS : AuditActions.FIRST_REJECT,
                ArticleStatus.PENDING, to, remark);
        return to;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int finalAudit(Long id, ArticleAuditDTO dto) {
        LoginUserVO auditor = requireLoginUser();
        CmsArticle exist = requireExistingArticle(id);
        if (!Integer.valueOf(ArticleStatus.FINAL_PENDING).equals(exist.getStatus())) {
            throw new BusinessException(400, "仅「初审通过·待终审」状态的文章允许执行终审操作");
        }
        boolean approved = Boolean.TRUE.equals(dto.getApproved());
        String remark = approved
                ? (StringUtils.isBlank(dto.getRemark()) ? "终审通过" : dto.getRemark().trim())
                : requireRejectRemark(dto);
        int to = approved ? ArticleStatus.PUBLISHED : ArticleStatus.REJECTED;
        transition(id, ArticleStatus.FINAL_PENDING, to, auditor.getId(), remark,
                approved ? LocalDateTime.now() : null);
        auditService.record(id, approved ? AuditActions.FINAL_PASS : AuditActions.FINAL_REJECT,
                ArticleStatus.FINAL_PENDING, to, remark);
        return to;
    }

    @Override
    public List<CmsAuditRecord> listAuditRecords(Long id) {
        requireExistingArticle(id);
        return auditService.listByArticle(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offline(Long id) {
        CmsArticle exist = requireExistingArticle(id);
        if (!Integer.valueOf(ArticleStatus.PUBLISHED).equals(exist.getStatus())) {
            throw new BusinessException(400, "仅已发布状态的文章允许下架");
        }
        LoginUserVO operator = SecurityContext.get();
        transition(id, ArticleStatus.PUBLISHED, ArticleStatus.OFFLINE,
                operator == null ? null : operator.getId(), "下架", null);
        auditService.record(id, AuditActions.OFFLINE, ArticleStatus.PUBLISHED,
                ArticleStatus.OFFLINE, null);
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

    /**
     * 执行一次带前置状态校验的流转。
     *
     * @throws BusinessException 影响行数为 0 时抛 409：说明状态已经不是期望的前置状态
     *                           （并发审核、或别人先改了状态），让前端提示用户刷新
     */
    private void transition(Long articleId, int fromStatus, int toStatus, Long auditorId,
                            String auditRemark, LocalDateTime publishTime) {
        int affected = articleMapper.updateStatusWithCas(articleId, fromStatus, toStatus,
                auditorId, auditRemark, publishTime);
        if (affected == 0) {
            throw new BusinessException(409, "文章状态已发生变化（可能已被其他审核员处理），请刷新后重试");
        }
    }

    private String requireRejectRemark(ArticleAuditDTO dto) {
        if (StringUtils.isBlank(dto.getRemark())) {
            throw new BusinessException(400, "审核驳回时必须填写驳回原因");
        }
        return dto.getRemark().trim();
    }

    /** 只有编辑角色（且不是管理员/审核员）才需要强制看自己的文章 */
    private boolean isEditorOnly(LoginUserVO user) {
        if (user == null || user.getId() == null || user.getRoles() == null) {
            return false;
        }
        Set<String> roles = user.getRoles();
        return roles.contains(RoleCodes.EDITOR)
                && !roles.contains(RoleCodes.ADMIN)
                && !roles.contains(RoleCodes.AUDITOR);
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
