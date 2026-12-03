package com.cms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.entity.CmsMedia;
import org.springframework.web.multipart.MultipartFile;

/** 媒体素材库业务接口 */
public interface MediaService {

    CmsMedia upload(MultipartFile file, String realUploadRoot);

    IPage<CmsMedia> pageQuery(int page, int size, String fileType, String keyword);

    void delete(Long id);
}
