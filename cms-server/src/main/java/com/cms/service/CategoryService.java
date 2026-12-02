package com.cms.service;

import com.cms.dto.CategorySaveDTO;
import com.cms.vo.CategoryTreeVO;

import java.util.List;

/** 多级内容分类服务接口 */
public interface CategoryService {

    List<CategoryTreeVO> listTree(Integer status);

    Long create(CategorySaveDTO dto);

    void update(Long id, CategorySaveDTO dto);

    void updateStatus(Long id, Integer status);

    void delete(Long id);
}
