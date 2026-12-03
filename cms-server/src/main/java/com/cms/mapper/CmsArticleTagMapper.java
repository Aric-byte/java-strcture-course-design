package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.CmsArticleTag;
import com.cms.entity.CmsTag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 文章-标签关联持久层 */
@Mapper
public interface CmsArticleTagMapper extends BaseMapper<CmsArticleTag> {

    /** 批量插入文章与标签关联 */
    int batchInsert(@Param("articleId") Long articleId, @Param("tagIds") List<Long> tagIds);

    /** 查询指定文章关联的所有未删除标签 */
    List<CmsTag> selectTagsByArticleId(@Param("articleId") Long articleId);
}
