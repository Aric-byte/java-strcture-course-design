package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.CmsCategory;
import com.cms.vo.CategoryTreeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 多级分类持久层 */
@Mapper
public interface CmsCategoryMapper extends BaseMapper<CmsCategory> {

    /** 一次查询所有未删除分类及其关联的未删除文章数（避免 N+1） */
    List<CategoryTreeVO> selectAllWithArticleCount(@Param("status") Integer status);
}
