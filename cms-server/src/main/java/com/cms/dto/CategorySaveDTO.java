package com.cms.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 新增/修改内容分类请求参数 */
public class CategorySaveDTO {

    /** 父分类 ID，默认 0 表示顶级分类 */
    private Long parentId = 0L;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称长度不能超过 50")
    private String name;

    @Min(value = 0, message = "排序号不能为负数")
    private Integer sortOrder = 0;

    @Min(value = 0, message = "状态只能为 0（停用）或 1（启用）")
    @Max(value = 1, message = "状态只能为 0（停用）或 1（启用）")
    private Integer status = 1;

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
