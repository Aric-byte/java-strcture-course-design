package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.entity.CmsMedia;
import com.cms.mapper.CmsMediaMapper;
import com.cms.service.MediaService;
import com.cms.vo.LoginUserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

/** 媒体素材库业务实现：扩展名白名单校验、UUID 防重命名落盘与元数据入库 */
@Service
public class MediaServiceImpl implements MediaService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_EXT = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg",
            "pdf", "doc", "docx", "xls", "xlsx", "mp4", "mp3"
    );
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg");

    @Autowired
    private CmsMediaMapper mediaMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CmsMedia upload(MultipartFile file, String realUploadRoot) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(400, "文件大小不能超过 10MB");
        }
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank()) {
            throw new BusinessException(400, "文件名不能为空");
        }
        String ext = extractExt(original);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException(400, "不支持的文件扩展名：." + ext);
        }

        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        File targetDir = new File(realUploadRoot, datePath);
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw new BusinessException(500, "创建上传目录失败");
        }
        File dest = new File(targetDir, storedName);
        try {
            file.transferTo(dest);
        } catch (IOException e) {
            throw new BusinessException(500, "保存文件失败：" + e.getMessage());
        }

        LoginUserVO current = SecurityContext.get();
        CmsMedia media = new CmsMedia();
        media.setFileName(original.length() > 200 ? original.substring(0, 200) : original);
        media.setStoredName(storedName);
        media.setFileUrl("/uploads/" + datePath + "/" + storedName);
        media.setFileType(resolveType(ext, file.getContentType()));
        media.setContentType(file.getContentType());
        media.setFileSize(file.getSize());
        media.setUploaderId(current != null ? current.getId() : 0L);
        mediaMapper.insert(media);
        return media;
    }

    @Override
    public IPage<CmsMedia> pageQuery(int page, int size, String fileType, String keyword) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于等于 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页条数必须在 1~" + MAX_PAGE_SIZE + " 之间");
        }
        LambdaQueryWrapper<CmsMedia> qw = new LambdaQueryWrapper<CmsMedia>()
                .eq(StringUtils.isNotBlank(fileType), CmsMedia::getFileType, fileType)
                .like(StringUtils.isNotBlank(keyword), CmsMedia::getFileName, keyword)
                .orderByDesc(CmsMedia::getId);
        return mediaMapper.selectPage(new Page<>(page, size), qw);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        CmsMedia exist = mediaMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(404, "素材不存在，ID：" + id);
        }
        mediaMapper.deleteById(id);
    }

    private String extractExt(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            throw new BusinessException(400, "文件缺少扩展名");
        }
        return filename.substring(idx + 1).toLowerCase();
    }

    private String resolveType(String ext, String contentType) {
        if (IMAGE_EXT.contains(ext) || (contentType != null && contentType.startsWith("image/"))) {
            return "image";
        }
        if ("mp4".equals(ext) || (contentType != null && contentType.startsWith("video/"))) {
            return "video";
        }
        if ("mp3".equals(ext) || (contentType != null && contentType.startsWith("audio/"))) {
            return "audio";
        }
        if ("pdf".equals(ext)) {
            return "pdf";
        }
        return "doc";
    }
}
