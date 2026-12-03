package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.CmsArticleExt;
import org.apache.ibatis.annotations.Mapper;

/** 文章正文扩展表 Mapper（1:1） */
@Mapper
public interface CmsArticleExtMapper extends BaseMapper<CmsArticleExt> {
}
