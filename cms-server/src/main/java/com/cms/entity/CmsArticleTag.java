package com.cms.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;

/** 文章-标签关联实体，对应 cms_article_tag 表 */
@TableName("cms_article_tag")
public class CmsArticleTag implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long articleId;

    private Long tagId;

    public CmsArticleTag() {
    }

    public CmsArticleTag(Long articleId, Long tagId) {
        this.articleId = articleId;
        this.tagId = tagId;
    }

    public Long getArticleId() { return articleId; }
    public void setArticleId(Long articleId) { this.articleId = articleId; }
    public Long getTagId() { return tagId; }
    public void setTagId(Long tagId) { this.tagId = tagId; }
}
