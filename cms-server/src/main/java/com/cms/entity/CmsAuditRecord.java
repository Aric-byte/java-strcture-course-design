package com.cms.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.cms.common.ArticleStatus;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文章审核流转记录，对应 cms_audit_record 表。
 *
 * <p>为什么单独建表而不是只靠 cms_article.audit_remark 一个字段？
 * 一篇文章可能经历「提交 → 初审通过 → 终审驳回 → 作者修改 → 再提交 → 初审通过 → 终审通过」
 * 多轮流转，只存最后一次意见会丢掉中间过程；单独建表后可以回答
 * 「谁在什么时候把它从待审核改成了待终审」，这也是审计要求。</p>
 */
@TableName("cms_audit_record")
public class CmsAuditRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long articleId;

    private Long auditorId;

    private String auditorName;

    /** 动作：SUBMIT / FIRST_PASS / FIRST_REJECT / FINAL_PASS / FINAL_REJECT / AUDIT_PASS / AUDIT_REJECT / OFFLINE */
    private String action;

    private Integer fromStatus;

    private Integer toStatus;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getArticleId() {
        return articleId;
    }

    public void setArticleId(Long articleId) {
        this.articleId = articleId;
    }

    public Long getAuditorId() {
        return auditorId;
    }

    public void setAuditorId(Long auditorId) {
        this.auditorId = auditorId;
    }

    public String getAuditorName() {
        return auditorName;
    }

    public void setAuditorName(String auditorName) {
        this.auditorName = auditorName;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public Integer getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(Integer fromStatus) {
        this.fromStatus = fromStatus;
    }

    public Integer getToStatus() {
        return toStatus;
    }

    public void setToStatus(Integer toStatus) {
        this.toStatus = toStatus;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    /** 派生字段：流转前状态的中文描述（只读，方便前端直接展示，不落库） */
    public String getFromStatusText() {
        return ArticleStatus.textOf(fromStatus);
    }

    /** 派生字段：流转后状态的中文描述（只读，不落库） */
    public String getToStatusText() {
        return ArticleStatus.textOf(toStatus);
    }
}
