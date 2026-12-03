package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.CmsTag;
import org.apache.ibatis.annotations.Mapper;

/** 内容标签持久层 */
@Mapper
public interface CmsTagMapper extends BaseMapper<CmsTag> {
}
