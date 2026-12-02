package com.cms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 新增/编辑文章请求参数 */
public class ArticleSaveDTO {

    @NotBlank(message = "文章标题不能为空")
    @Size(max = 150, message = "文章标题长度不能超过 150")
    private String title;

    @Size(max = 300, message = "文章摘要长度不能超过 300")
    private String summary;

    @NotBlank(message = "文章正文不能为空")
    private String content;

    @NotNull(message = "所属分类不能为空")
    private Long categoryId;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }
}
