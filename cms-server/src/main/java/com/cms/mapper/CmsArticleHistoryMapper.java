package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.CmsArticleHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 文章历史快照 Mapper */
@Mapper
public interface CmsArticleHistoryMapper extends BaseMapper<CmsArticleHistory> {

    /** 当前文章最大版本号；无历史时返回 null */
    @Select("SELECT MAX(version) FROM cms_article_history WHERE article_id = #{articleId}")
    Integer selectMaxVersion(@Param("articleId") Long articleId);
}
