package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.CmsSensitiveWord;
import org.apache.ibatis.annotations.Mapper;

/** 敏感词库 Mapper */
@Mapper
public interface CmsSensitiveWordMapper extends BaseMapper<CmsSensitiveWord> {
}
