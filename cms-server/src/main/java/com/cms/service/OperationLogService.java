package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.dto.OpLogQueryDTO;
import com.cms.entity.SysOperationLog;

/** 系统操作日志服务接口 */
public interface OperationLogService {

    void saveLog(SysOperationLog log);

    IPage<SysOperationLog> pageQuery(int page, int size, OpLogQueryDTO query);
}
