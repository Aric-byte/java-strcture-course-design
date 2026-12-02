package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.dto.UserQueryDTO;
import com.cms.vo.UserVO;

import java.util.List;

/** 用户管理服务接口 */
public interface UserService {

    IPage<UserVO> pageQuery(int page, int size, UserQueryDTO query);

    void updateStatus(Long userId, Integer status);

    void assignRoles(Long userId, List<Long> roleIds);

    void deleteUser(Long userId);
}
