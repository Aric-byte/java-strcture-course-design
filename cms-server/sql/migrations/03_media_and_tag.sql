-- ============================================================
--  成员 C 增量迁移脚本：媒体素材库 & 多标签关联 (v1.1-C)
--  目标库：MySQL 8.0+ (ssm_cms)
--  说明：幂等可重复执行，不影响 init.sql 基线
-- ============================================================

USE ssm_cms;

-- 1. 媒体素材库表 cms_media
CREATE TABLE IF NOT EXISTS cms_media (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '素材ID',
    file_name     VARCHAR(200) NOT NULL                   COMMENT '原始文件名',
    stored_name   VARCHAR(100) NOT NULL                   COMMENT '存储文件名(UUID+后缀)',
    file_url      VARCHAR(500) NOT NULL                   COMMENT '访问相对URL',
    file_type     VARCHAR(30)  NOT NULL DEFAULT 'image'   COMMENT '类型：image/video/pdf/doc/other',
    content_type  VARCHAR(100) DEFAULT NULL               COMMENT 'MIME类型',
    file_size     BIGINT       NOT NULL DEFAULT 0         COMMENT '文件大小(字节)',
    uploader_id   BIGINT       NOT NULL                   COMMENT '上传人ID',
    deleted       TINYINT      NOT NULL DEFAULT 0         COMMENT '逻辑删除：0未删 1已删',
    create_by     VARCHAR(50)  DEFAULT 'system'           COMMENT '创建人',
    update_by     VARCHAR(50)  DEFAULT 'system'           COMMENT '更新人',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_media_type_deleted (file_type, deleted),
    INDEX idx_media_uploader (uploader_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '媒体素材库表';

-- 2. 内容标签表 cms_tag
CREATE TABLE IF NOT EXISTS cms_tag (
    id          BIGINT      PRIMARY KEY AUTO_INCREMENT COMMENT '标签ID',
    name        VARCHAR(50) NOT NULL                   COMMENT '标签名称(唯一)',
    color       VARCHAR(20) NOT NULL DEFAULT '#2563eb' COMMENT '展示色值',
    deleted     TINYINT     NOT NULL DEFAULT 0         COMMENT '逻辑删除：0未删 1已删',
    create_by   VARCHAR(50) DEFAULT 'system'           COMMENT '创建人',
    update_by   VARCHAR(50) DEFAULT 'system'           COMMENT '更新人',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT uk_cms_tag_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '内容标签表';

-- 3. 文章-标签多对多关联表 cms_article_tag
CREATE TABLE IF NOT EXISTS cms_article_tag (
    article_id BIGINT NOT NULL COMMENT '文章ID',
    tag_id     BIGINT NOT NULL COMMENT '标签ID',
    PRIMARY KEY (article_id, tag_id),
    INDEX idx_at_tag_id (tag_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章标签关联表';

-- 4. 初始标签种子数据
INSERT IGNORE INTO cms_tag (id, name, color) VALUES
(1, 'Spring 6', '#2563eb'),
(2, 'MyBatis-Plus', '#059669'),
(3, 'SQL优化', '#d97706'),
(4, '架构设计', '#7c3aed'),
(5, '企业公告', '#dc2626');

INSERT IGNORE INTO cms_article_tag (article_id, tag_id) VALUES
(1, 1), (1, 2),
(2, 2), (2, 3),
(3, 4);
