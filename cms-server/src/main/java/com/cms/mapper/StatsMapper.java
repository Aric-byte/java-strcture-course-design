package com.cms.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/** 工作台统计持久层 */
@Mapper
public interface StatsMapper {

    List<Map<String, Object>> countByStatus(@Param("authorId") Long authorId);

    Long sumTotalViews();

    List<Map<String, Object>> selectCategoryDistribution();

    List<Map<String, Object>> selectTopPublishedArticles(@Param("limit") int limit);

    int incrementArticleViewCount(@Param("id") Long id);
}
