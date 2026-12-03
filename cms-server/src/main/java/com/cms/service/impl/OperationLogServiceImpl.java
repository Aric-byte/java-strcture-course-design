package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.common.BusinessException;
import com.cms.dto.OpLogQueryDTO;
import com.cms.entity.SysOperationLog;
import com.cms.mapper.SysOperationLogMapper;
import com.cms.service.OperationLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** 系统操作日志业务实现 */
@Service
public class OperationLogServiceImpl implements OperationLogService {

    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private SysOperationLogMapper operationLogMapper;

    @Override
    public void saveLog(SysOperationLog log) {
        if (log.getCreateTime() == null) {
            log.setCreateTime(LocalDateTime.now());
        }
        operationLogMapper.insert(log);
    }

    @Override
    public IPage<SysOperationLog> pageQuery(int page, int size, OpLogQueryDTO query) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于等于 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页条数必须在 1~" + MAX_PAGE_SIZE + " 之间");
        }
        OpLogQueryDTO q = query == null ? new OpLogQueryDTO() : query;
        LambdaQueryWrapper<SysOperationLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.isNotBlank(q.getModule()), SysOperationLog::getModule, q.getModule())
                .like(StringUtils.isNotBlank(q.getOperatorName()), SysOperationLog::getOperatorName, q.getOperatorName())
                .eq(q.getSuccess() != null, SysOperationLog::getSuccess, q.getSuccess())
                .ge(q.getStartTime() != null, SysOperationLog::getCreateTime, q.getStartTime())
                .le(q.getEndTime() != null, SysOperationLog::getCreateTime, q.getEndTime())
                .orderByDesc(SysOperationLog::getId);
        return operationLogMapper.selectPage(new Page<>(page, size), wrapper);
    }
}
