package com.cms.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.dto.OpLogQueryDTO;
import com.cms.entity.SysOperationLog;
import com.cms.service.OperationLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 系统操作审计日志查询接口 */
@RestController
@RequestMapping("/logs")
public class OperationLogController {

    @Autowired
    private OperationLogService operationLogService;

    @GetMapping
    @RequirePerm("sys:log:list")
    public Result<IPage<SysOperationLog>> page(@RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "10") int size,
                                               OpLogQueryDTO query) {
        return Result.ok(operationLogService.pageQuery(page, size, query));
    }
}
