package com.cms.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** 批量操作 ID 集合请求 */
public class BatchIdsDTO {

    @NotEmpty(message = "请至少选择一条记录")
    private List<Long> ids;

    public List<Long> getIds() {
        return ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }
}
