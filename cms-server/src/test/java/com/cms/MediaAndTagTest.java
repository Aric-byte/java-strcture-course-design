package com.cms;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cms.common.BusinessException;
import com.cms.common.SecurityContext;
import com.cms.config.SpringConfig;
import com.cms.dto.TagSaveDTO;
import com.cms.entity.CmsMedia;
import com.cms.entity.CmsTag;
import com.cms.service.MediaService;
import com.cms.service.TagService;
import com.cms.vo.LoginUserVO;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** 成员 C 媒体素材上传与多标签批量关联单元测试 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class MediaAndTagTest {

    @Autowired
    private MediaService mediaService;

    @Autowired
    private TagService tagService;

    @Autowired
    private DataSource dataSource;

    @Before
    public void setUp() throws Exception {
        ScriptUtils.executeSqlScript(dataSource.getConnection(),
                new FileSystemResource("sql/migrations/03_media_and_tag.sql"));

        LoginUserVO editor = new LoginUserVO();
        editor.setId(2L);
        editor.setUsername("editor1");
        editor.setNickname("编辑小王");
        editor.setRoles(Set.of("EDITOR"));
        SecurityContext.set(editor);
    }

    @After
    public void tearDown() {
        SecurityContext.clear();
    }

    @Test
    @Transactional
    public void testUploadValidImageAndRejectDangerousExt() throws Exception {
        File tempDir = Files.createTempDirectory("cms-media-ut").toFile();
        try {
            MockMultipartFile png = new MockMultipartFile(
                    "file", "cover.png", "image/png", new byte[]{1, 2, 3, 4});
            CmsMedia saved = mediaService.upload(png, tempDir.getAbsolutePath());
            assertNotNull(saved.getId());
            assertEquals("image", saved.getFileType());
            assertTrue(saved.getFileUrl().startsWith("/uploads/"));

            IPage<CmsMedia> page = mediaService.pageQuery(1, 10, "image", "cover");
            assertTrue(page.getTotal() >= 1);

            MockMultipartFile jsp = new MockMultipartFile(
                    "file", "shell.jsp", "text/plain", "bad".getBytes(StandardCharsets.UTF_8));
            try {
                mediaService.upload(jsp, tempDir.getAbsolutePath());
                fail("危险扩展名应当被拦截");
            } catch (BusinessException ex) {
                assertEquals(Integer.valueOf(400), ex.getCode());
            }
        } finally {
            deleteRecursively(tempDir);
        }
    }

    @Test
    @Transactional
    public void testTagCreateAndBatchBind() {
        TagSaveDTO dto = new TagSaveDTO();
        dto.setName("UT_Vue3_" + System.currentTimeMillis());
        dto.setColor("#0ea5e9");
        Long tagId = tagService.create(dto);
        assertNotNull(tagId);

        tagService.bindArticleTags(1L, List.of(1L, tagId));
        List<CmsTag> tags = tagService.getArticleTags(1L);
        assertTrue(tags.stream().anyMatch(t -> t.getId().equals(tagId)));

        tagService.delete(tagId);
        List<CmsTag> afterDelete = tagService.getArticleTags(1L);
        assertTrue(afterDelete.stream().noneMatch(t -> t.getId().equals(tagId)));
    }

    private void deleteRecursively(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteRecursively(c);
            }
        }
        file.delete();
    }
}
