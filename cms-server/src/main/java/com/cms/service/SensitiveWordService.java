package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.dto.SensitiveWordSaveDTO;
import com.cms.entity.CmsSensitiveWord;

/** 敏感词库管理服务 */
public interface SensitiveWordService {

    IPage<CmsSensitiveWord> page(int page, int size, String keyword, Integer status);

    Long create(SensitiveWordSaveDTO dto);

    void update(Long id, SensitiveWordSaveDTO dto);

    void delete(Long id);

    void updateStatus(Long id, Integer status);

    /** 热刷新 DFA 词库，返回加载的启用词条数 */
    int reload();
}
