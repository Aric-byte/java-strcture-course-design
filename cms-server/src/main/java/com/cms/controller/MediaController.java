package com.cms.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.annotation.OpLog;
import com.cms.annotation.RequirePerm;
import com.cms.common.Result;
import com.cms.entity.CmsMedia;
import com.cms.service.MediaService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 媒体素材库管理接口 */
@RestController
@RequestMapping("/media")
public class MediaController {

    @Autowired
    private MediaService mediaService;

    @PostMapping("/upload")
    @RequirePerm("cms:article:write")
    @OpLog(module = "MEDIA", action = "上传媒体素材")
    public Result<CmsMedia> upload(@RequestParam("file") MultipartFile file,
                                   HttpServletRequest request) {
        String uploadRoot = request.getServletContext().getRealPath("/uploads");
        if (uploadRoot == null) {
            uploadRoot = System.getProperty("java.io.tmpdir") + "/cms-uploads";
        }
        return Result.ok("上传成功", mediaService.upload(file, uploadRoot));
    }

    @GetMapping
    @RequirePerm("cms:article:list")
    public Result<IPage<CmsMedia>> page(@RequestParam(name = "page", defaultValue = "1") int page,
                                        @RequestParam(name = "size", defaultValue = "12") int size,
                                        @RequestParam(name = "fileType", required = false) String fileType,
                                        @RequestParam(name = "keyword", required = false) String keyword) {
        return Result.ok(mediaService.pageQuery(page, size, fileType, keyword));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("cms:article:delete")
    @OpLog(module = "MEDIA", action = "删除媒体素材")
    public Result<Void> delete(@PathVariable("id") Long id) {
        mediaService.delete(id);
        return Result.ok("删除成功", null);
    }
}
