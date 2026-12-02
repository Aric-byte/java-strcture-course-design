package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.common.BusinessException;
import com.cms.dto.UserQueryDTO;
import com.cms.entity.SysRole;
import com.cms.entity.SysUser;
import com.cms.mapper.SysRoleMapper;
import com.cms.mapper.SysUserMapper;
import com.cms.service.UserService;
import com.cms.vo.UserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 用户管理业务实现 */
@Service
public class UserServiceImpl implements UserService {

    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private SysRoleMapper sysRoleMapper;

    @Override
    public IPage<UserVO> pageQuery(int page, int size, UserQueryDTO query) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于等于 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页条数必须在 1~" + MAX_PAGE_SIZE + " 之间");
        }
        UserQueryDTO q = query == null ? new UserQueryDTO() : query;
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            wrapper.and(w -> w.like(SysUser::getUsername, kw).or().like(SysUser::getNickname, kw));
        }
        wrapper.eq(q.getStatus() != null, SysUser::getStatus, q.getStatus())
                .orderByDesc(SysUser::getId);

        Page<SysUser> entityPage = sysUserMapper.selectPage(new Page<>(page, size), wrapper);
        List<SysUser> users = entityPage.getRecords();

        Map<Long, List<String>> roleMap = new HashMap<>();
        if (!users.isEmpty()) {
            List<Long> userIds = users.stream().map(SysUser::getId).collect(Collectors.toList());
            List<Map<String, Object>> rows = sysUserMapper.selectRoleCodesByUserIds(userIds);
            for (Map<String, Object> row : rows) {
                Long uid = ((Number) row.get("userId")).longValue();
                String code = String.valueOf(row.get("roleCode"));
                roleMap.computeIfAbsent(uid, k -> new ArrayList<>()).add(code);
            }
        }

        Page<UserVO> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        List<UserVO> voList = users.stream().map(u -> {
            UserVO vo = new UserVO();
            vo.setId(u.getId());
            vo.setUsername(u.getUsername());
            vo.setNickname(u.getNickname());
            vo.setEmail(u.getEmail());
            vo.setStatus(u.getStatus());
            vo.setCreateTime(u.getCreateTime());
            vo.setRoles(roleMap.getOrDefault(u.getId(), Collections.emptyList()));
            return vo;
        }).collect(Collectors.toList());
        voPage.setRecords(voList);
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long userId, Integer status) {
        SysUser user = requireExistingUser(userId);
        if ("admin".equalsIgnoreCase(user.getUsername()) && Integer.valueOf(0).equals(status)) {
            throw new BusinessException(400, "禁止禁用系统超级管理员账号");
        }
        user.setStatus(status);
        sysUserMapper.updateById(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long userId, List<Long> roleIds) {
        requireExistingUser(userId);
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BusinessException(400, "至少需要分配一个角色");
        }
        List<Long> distinctIds = roleIds.stream().distinct().collect(Collectors.toList());
        Long validCount = sysRoleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .in(SysRole::getId, distinctIds)
                .eq(SysRole::getStatus, 1));
        if (validCount == null || validCount.intValue() != distinctIds.size()) {
            throw new BusinessException(400, "包含不存在或已停用的角色 ID");
        }

        sysUserMapper.deleteUserRoles(userId);
        for (Long roleId : distinctIds) {
            sysUserMapper.insertUserRole(userId, roleId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long userId) {
        SysUser user = requireExistingUser(userId);
        if ("admin".equalsIgnoreCase(user.getUsername())) {
            throw new BusinessException(400, "禁止删除系统超级管理员账号");
        }
        sysUserMapper.deleteById(userId);
    }

    private SysUser requireExistingUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在，ID：" + userId);
        }
        return user;
    }
}
