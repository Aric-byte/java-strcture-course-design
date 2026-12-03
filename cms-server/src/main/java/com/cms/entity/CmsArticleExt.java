package com.cms.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文章正文扩展表（1:1 垂直拆分）。
 *
 * <p>cms_article 保留 content 作为过渡兼容列，列表 SQL 不查询正文；
 * 详情优先读本表，回退到 cms_article.content。</p>
 */
@TableName("cms_article_ext")
public class CmsArticleExt implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 文章ID，与 cms_article.id 一对一 */
    @TableId(value = "article_id", type = IdType.INPUT)
    private Long articleId;

    /** 富文本正文 */
    private String contentHtml;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    public Long getArticleId() {
        return articleId;
    }

    public void setArticleId(Long articleId) {
        this.articleId = articleId;
    }

    public String getContentHtml() {
        return contentHtml;
    }

    public void setContentHtml(String contentHtml) {
        this.contentHtml = contentHtml;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
