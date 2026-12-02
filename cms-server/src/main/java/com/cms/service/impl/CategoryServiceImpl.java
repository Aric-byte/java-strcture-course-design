package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cms.common.BusinessException;
import com.cms.dto.CategorySaveDTO;
import com.cms.entity.CmsArticle;
import com.cms.entity.CmsCategory;
import com.cms.mapper.CmsArticleMapper;
import com.cms.mapper.CmsCategoryMapper;
import com.cms.service.CategoryService;
import com.cms.vo.CategoryTreeVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 多级内容分类业务实现 */
@Service
public class CategoryServiceImpl implements CategoryService {

    @Autowired
    private CmsCategoryMapper categoryMapper;

    @Autowired
    private CmsArticleMapper articleMapper;

    @Override
    public List<CategoryTreeVO> listTree(Integer status) {
        List<CategoryTreeVO> flat = categoryMapper.selectAllWithArticleCount(status);
        Map<Long, CategoryTreeVO> nodeMap = new LinkedHashMap<>();
        for (CategoryTreeVO node : flat) {
            nodeMap.put(node.getId(), node);
        }
        List<CategoryTreeVO> roots = new ArrayList<>();
        for (CategoryTreeVO node : flat) {
            Long pid = node.getParentId() == null ? 0L : node.getParentId();
            if (pid == 0L || !nodeMap.containsKey(pid)) {
                roots.add(node);
            } else {
                nodeMap.get(pid).getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CategorySaveDTO dto) {
        Long parentId = dto.getParentId() == null ? 0L : dto.getParentId();
        validateParentExists(parentId);
        checkSiblingNameUnique(parentId, dto.getName().trim(), null);

        CmsCategory category = new CmsCategory();
        category.setParentId(parentId);
        category.setName(dto.getName().trim());
        category.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        category.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        categoryMapper.insert(category);
        return category.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CategorySaveDTO dto) {
        CmsCategory exist = requireExisting(id);
        Long parentId = dto.getParentId() == null ? 0L : dto.getParentId();
        if (id.equals(parentId)) {
            throw new BusinessException(400, "父分类不能设置为自身");
        }
        validateParentExists(parentId);
        ensureNoCycle(id, parentId);
        checkSiblingNameUnique(parentId, dto.getName().trim(), id);

        exist.setParentId(parentId);
        exist.setName(dto.getName().trim());
        if (dto.getSortOrder() != null) {
            exist.setSortOrder(dto.getSortOrder());
        }
        if (dto.getStatus() != null) {
            exist.setStatus(dto.getStatus());
        }
        categoryMapper.updateById(exist);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        CmsCategory exist = requireExisting(id);
        exist.setStatus(status);
        categoryMapper.updateById(exist);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireExisting(id);
        Long childCount = categoryMapper.selectCount(new LambdaQueryWrapper<CmsCategory>()
                .eq(CmsCategory::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new BusinessException(400, "该分类下仍有 " + childCount + " 个子分类，请先删除或移动子分类");
        }
        Long articleCount = articleMapper.selectCount(new LambdaQueryWrapper<CmsArticle>()
                .eq(CmsArticle::getCategoryId, id));
        if (articleCount != null && articleCount > 0) {
            throw new BusinessException(400, "该分类下仍关联 " + articleCount + " 篇文章，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    private CmsCategory requireExisting(Long id) {
        CmsCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(404, "分类不存在，ID：" + id);
        }
        return category;
    }

    private void validateParentExists(Long parentId) {
        if (parentId != 0L && categoryMapper.selectById(parentId) == null) {
            throw new BusinessException(400, "父分类不存在，ID：" + parentId);
        }
    }

    private void ensureNoCycle(Long currentId, Long targetParentId) {
        Long cursor = targetParentId;
        int guard = 0;
        while (cursor != null && cursor != 0L && guard++ < 32) {
            if (currentId.equals(cursor)) {
                throw new BusinessException(400, "父分类不能设置为自身的子孙节点");
            }
            CmsCategory parent = categoryMapper.selectById(cursor);
            cursor = parent == null ? 0L : parent.getParentId();
        }
    }

    private void checkSiblingNameUnique(Long parentId, String name, Long excludeId) {
        LambdaQueryWrapper<CmsCategory> wrapper = new LambdaQueryWrapper<CmsCategory>()
                .eq(CmsCategory::getParentId, parentId)
                .eq(CmsCategory::getName, name);
        if (excludeId != null) {
            wrapper.ne(CmsCategory::getId, excludeId);
        }
        if (categoryMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "同级分类下已存在同名分类：" + name);
        }
    }
}
