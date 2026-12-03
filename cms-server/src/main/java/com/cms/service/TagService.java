package com.cms.service;

import com.cms.dto.TagSaveDTO;
import com.cms.entity.CmsTag;

import java.util.List;

/** 内容标签与文章多标签关联业务接口 */
public interface TagService {

    List<CmsTag> listAll(String keyword);

    Long create(TagSaveDTO dto);

    void delete(Long id);

    List<CmsTag> getArticleTags(Long articleId);

    void bindArticleTags(Long articleId, List<Long> tagIds);
}
