package com.cms.service.impl;

import com.cms.common.SecurityContext;
import com.cms.entity.CmsAuditRecord;
import com.cms.mapper.CmsAuditRecordMapper;
import com.cms.service.AuditService;
import com.cms.vo.LoginUserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 审核记录服务实现。
 *
 * <p>操作人取自 {@link SecurityContext}（由登录拦截器写入），
 * 这样业务方法不用一路传 username 参数；没有登录上下文时记为 system，
 * 便于区分「人工操作」和「系统初始化/回填」。</p>
 */
@Service
public class AuditServiceImpl implements AuditService {

    @Autowired
    private CmsAuditRecordMapper auditRecordMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void record(Long articleId, String action, Integer fromStatus, Integer toStatus, String remark) {
        LoginUserVO current = SecurityContext.get();
        CmsAuditRecord record = new CmsAuditRecord();
        record.setArticleId(articleId);
        record.setAction(action);
        record.setFromStatus(fromStatus == null ? -1 : fromStatus);
        record.setToStatus(toStatus == null ? -1 : toStatus);
        record.setRemark(remark);
        if (current != null && current.getId() != null) {
            record.setAuditorId(current.getId());
            record.setAuditorName(current.getUsername());
        } else {
            record.setAuditorName("system");
        }
        auditRecordMapper.insert(record);
    }

    @Override
    public List<CmsAuditRecord> listByArticle(Long articleId) {
        return auditRecordMapper.selectByArticleId(articleId);
    }
}
