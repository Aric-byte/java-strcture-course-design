package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.cms.common.BusinessException;
import com.cms.entity.CmsArticle;
import com.cms.entity.CmsArticleTag;
import com.cms.entity.CmsTag;
import com.cms.dto.TagSaveDTO;
import com.cms.mapper.CmsArticleMapper;
import com.cms.mapper.CmsArticleTagMapper;
import com.cms.mapper.CmsTagMapper;
import com.cms.service.TagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** 内容标签与文章批量绑定实现 */
@Service
public class TagServiceImpl implements TagService {

    @Autowired
    private CmsTagMapper tagMapper;

    @Autowired
    private CmsArticleTagMapper articleTagMapper;

    @Autowired
    private CmsArticleMapper articleMapper;

    @Override
    public List<CmsTag> listAll(String keyword) {
        return tagMapper.selectList(new LambdaQueryWrapper<CmsTag>()
                .like(StringUtils.isNotBlank(keyword), CmsTag::getName, keyword)
                .orderByAsc(CmsTag::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(TagSaveDTO dto) {
        String name = dto.getName().trim();
        Long count = tagMapper.selectCount(new LambdaQueryWrapper<CmsTag>()
                .eq(CmsTag::getName, name));
        if (count != null && count > 0) {
            throw new BusinessException(400, "标签名称已存在：" + name);
        }
        CmsTag tag = new CmsTag();
        tag.setName(name);
        tag.setColor(StringUtils.isNotBlank(dto.getColor()) ? dto.getColor().trim() : "#2563eb");
        tagMapper.insert(tag);
        return tag.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (tagMapper.selectById(id) == null) {
            throw new BusinessException(404, "标签不存在，ID：" + id);
        }
        articleTagMapper.delete(new LambdaQueryWrapper<CmsArticleTag>()
                .eq(CmsArticleTag::getTagId, id));
        tagMapper.deleteById(id);
    }

    @Override
    public List<CmsTag> getArticleTags(Long articleId) {
        return articleTagMapper.selectTagsByArticleId(articleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindArticleTags(Long articleId, List<Long> tagIds) {
        CmsArticle article = articleMapper.selectById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在，ID：" + articleId);
        }
        articleTagMapper.delete(new LambdaQueryWrapper<CmsArticleTag>()
                .eq(CmsArticleTag::getArticleId, articleId));
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        List<Long> distinctIds = tagIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (distinctIds.isEmpty()) {
            return;
        }
        Long validCount = tagMapper.selectCount(new LambdaQueryWrapper<CmsTag>()
                .in(CmsTag::getId, distinctIds));
        if (validCount == null || validCount != distinctIds.size()) {
            throw new BusinessException(400, "存在无效的标签 ID");
        }
        articleTagMapper.batchInsert(articleId, distinctIds);
    }
}
