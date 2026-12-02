package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.dto.ArticleQueryDTO;
import com.cms.entity.CmsArticle;
import com.cms.vo.ArticleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 文章持久层：单表 CRUD 走 BaseMapper，分页列表与详情走 XML LEFT JOIN 避免 N+1 */
@Mapper
public interface CmsArticleMapper extends BaseMapper<CmsArticle> {

    IPage<ArticleVO> selectArticlePage(Page<ArticleVO> page, @Param("q") ArticleQueryDTO query);

    ArticleVO selectArticleDetail(@Param("id") Long id);
}
