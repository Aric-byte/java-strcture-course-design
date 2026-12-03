package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.common.BusinessException;
import com.cms.dto.SensitiveWordSaveDTO;
import com.cms.entity.CmsSensitiveWord;
import com.cms.mapper.CmsSensitiveWordMapper;
import com.cms.service.SensitiveWordService;
import com.cms.util.SensitiveWordFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 敏感词库管理实现：写操作成功后立即热刷新 DFA 树 */
@Service
public class SensitiveWordServiceImpl implements SensitiveWordService {

    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private CmsSensitiveWordMapper sensitiveWordMapper;

    @Autowired
    private SensitiveWordFilter sensitiveWordFilter;

    @Override
    public IPage<CmsSensitiveWord> page(int page, int size, String keyword, Integer status) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于等于 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页条数必须在 1~" + MAX_PAGE_SIZE + " 之间");
        }
        LambdaQueryWrapper<CmsSensitiveWord> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(keyword)) {
            wrapper.like(CmsSensitiveWord::getWord, keyword.trim());
        }
        if (status != null) {
            wrapper.eq(CmsSensitiveWord::getStatus, status);
        }
        wrapper.orderByDesc(CmsSensitiveWord::getId);
        return sensitiveWordMapper.selectPage(new Page<>(page, size), wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(SensitiveWordSaveDTO dto) {
        String word = normalizeWord(dto.getWord());
        requireUniqueWord(word, null);
        CmsSensitiveWord entity = new CmsSensitiveWord();
        entity.setWord(word);
        entity.setReplaceWord(normalizeReplacement(dto.getReplaceWord()));
        entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        sensitiveWordMapper.insert(entity);
        sensitiveWordFilter.reload();
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SensitiveWordSaveDTO dto) {
        CmsSensitiveWord exist = requireExisting(id);
        String word = normalizeWord(dto.getWord());
        requireUniqueWord(word, id);
        exist.setWord(word);
        exist.setReplaceWord(normalizeReplacement(dto.getReplaceWord()));
        if (dto.getStatus() != null) {
            exist.setStatus(dto.getStatus());
        }
        sensitiveWordMapper.updateById(exist);
        sensitiveWordFilter.reload();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireExisting(id);
        sensitiveWordMapper.deleteById(id);
        sensitiveWordFilter.reload();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(400, "状态只能为 0（停用）或 1（启用）");
        }
        CmsSensitiveWord exist = requireExisting(id);
        exist.setStatus(status);
        sensitiveWordMapper.updateById(exist);
        sensitiveWordFilter.reload();
    }

    @Override
    public int reload() {
        return sensitiveWordFilter.reload();
    }

    private CmsSensitiveWord requireExisting(Long id) {
        CmsSensitiveWord exist = sensitiveWordMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(404, "敏感词不存在，ID：" + id);
        }
        return exist;
    }

    private void requireUniqueWord(String word, Long excludeId) {
        LambdaQueryWrapper<CmsSensitiveWord> wrapper = new LambdaQueryWrapper<CmsSensitiveWord>()
                .eq(CmsSensitiveWord::getWord, word);
        if (excludeId != null) {
            wrapper.ne(CmsSensitiveWord::getId, excludeId);
        }
        Long count = sensitiveWordMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException(409, "敏感词已存在：" + word);
        }
    }

    private String normalizeWord(String word) {
        if (word == null || word.trim().isEmpty()) {
            throw new BusinessException(400, "敏感词不能为空");
        }
        return word.trim();
    }

    private String normalizeReplacement(String replacement) {
        return replacement == null || replacement.isEmpty() ? "***" : replacement;
    }
}
