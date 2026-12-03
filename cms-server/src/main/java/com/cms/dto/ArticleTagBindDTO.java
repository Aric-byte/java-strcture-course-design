package com.cms.dto;

import java.util.List;

/** 文章批量绑定标签参数 */
public class ArticleTagBindDTO {

    private List<Long> tagIds;

    public List<Long> getTagIds() { return tagIds; }
    public void setTagIds(List<Long> tagIds) { this.tagIds = tagIds; }
}
