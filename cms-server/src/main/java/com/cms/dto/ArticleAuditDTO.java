package com.cms.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 文章审核请求参数 */
public class ArticleAuditDTO {

    @NotNull(message = "审核结果不能为空（true 通过 / false 驳回）")
    private Boolean approved;

    @Size(max = 255, message = "审核意见长度不能超过 255")
    private String remark;

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
