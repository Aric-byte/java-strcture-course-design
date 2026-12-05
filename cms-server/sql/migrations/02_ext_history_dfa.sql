-- ============================================================
--  成员 B 增量迁移：文章正文垂直拆分 + 历史快照 + DFA 敏感词
--  版本：v1.2   日期：2026-12-03
--  目标库：ssm_cms（MySQL 8.0+ / utf8mb4）
--  说明：脚本可重复执行（CREATE TABLE IF NOT EXISTS / INSERT IGNORE）
--        先执行 sql/init.sql 与已有 migrations，再执行本脚本
-- ============================================================

USE ssm_cms;

-- ------------------------------------------------------------
-- 1. 文章正文垂直拆分表 cms_article_ext（1:1）
--    cms_article 保留 content 作为过渡兼容列，列表 SQL 不查正文
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cms_article_ext (
    article_id   BIGINT   NOT NULL                   COMMENT '文章ID（主键，关联 cms_article.id）',
    content_html LONGTEXT                             COMMENT '富文本正文',
    update_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (article_id),
    CONSTRAINT fk_article_ext_article FOREIGN KEY (article_id)
        REFERENCES cms_article (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章正文扩展表';

-- 存量正文迁移（幂等）：已存在的 article_id 不覆盖
INSERT IGNORE INTO cms_article_ext (article_id, content_html, update_time)
SELECT a.id, a.content, COALESCE(a.update_time, a.create_time, NOW())
FROM cms_article a
WHERE a.deleted = 0;

-- ------------------------------------------------------------
-- 2. 文章历史版本快照表 cms_article_history
--    每次编辑/回滚前留一条，version 从 1 递增
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cms_article_history (
    id               BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '快照ID',
    article_id       BIGINT       NOT NULL                   COMMENT '文章ID',
    version          INT          NOT NULL                   COMMENT '版本号，从1递增',
    title_snapshot   VARCHAR(200) DEFAULT NULL               COMMENT '标题快照',
    summary_snapshot VARCHAR(500) DEFAULT NULL               COMMENT '摘要快照',
    content_snapshot LONGTEXT                                 COMMENT '正文快照',
    operator_id      BIGINT       DEFAULT NULL               COMMENT '操作人用户ID',
    operator_name    VARCHAR(64)  DEFAULT NULL               COMMENT '操作人账号',
    change_reason    VARCHAR(255) DEFAULT NULL               COMMENT '变更原因',
    create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '快照时间',
    UNIQUE KEY uk_history_article_version (article_id, version),
    KEY idx_history_article (article_id, version)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章历史版本快照表';

-- ------------------------------------------------------------
-- 3. 敏感词库 cms_sensitive_word
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cms_sensitive_word (
    id           BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '敏感词ID',
    word         VARCHAR(100) NOT NULL                   COMMENT '敏感词',
    replace_word VARCHAR(50)  DEFAULT '***'              COMMENT '替换词',
    status       TINYINT      NOT NULL DEFAULT 1         COMMENT '状态：1启用 0停用',
    deleted      TINYINT      NOT NULL DEFAULT 0         COMMENT '逻辑删除：0未删 1已删',
    create_by    VARCHAR(50)  DEFAULT 'system'           COMMENT '创建人',
    update_by    VARCHAR(50)  DEFAULT 'system'           COMMENT '更新人',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_sensitive_word (word),
    KEY idx_sensitive_status (status, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '敏感词库';

-- 演示种子词（幂等）
INSERT IGNORE INTO cms_sensitive_word (word, replace_word, status, deleted, create_by, update_by)
VALUES ('测试敏感词', '***', 1, 0, 'system', 'system'),
       ('违规内容',   '***', 1, 0, 'system', 'system'),
       ('赌博',       '***', 1, 0, 'system', 'system'),
       ('诈骗',       '***', 1, 0, 'system', 'system'),
       ('代开发票',   '***', 1, 0, 'system', 'system'),
       ('加微信',     '***', 1, 0, 'system', 'system'),
       ('外链广告',   '***', 1, 0, 'system', 'system'),
       ('暴力',       '***', 1, 0, 'system', 'system');

-- ------------------------------------------------------------
-- 4. 敏感词管理权限点（复用 sys_permission，不新增表）
-- ------------------------------------------------------------
INSERT INTO sys_permission (perm_code, perm_name, resource_type, parent_id, sort_order)
SELECT 'cms:sensitive:list', '敏感词查询', 'API', 0, 45
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE perm_code = 'cms:sensitive:list');

INSERT INTO sys_permission (perm_code, perm_name, resource_type, parent_id, sort_order)
SELECT 'cms:sensitive:write', '敏感词维护（增删改/启停/热刷新）', 'API', 0, 46
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE perm_code = 'cms:sensitive:write');

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p
WHERE r.role_code = 'ADMIN' AND p.perm_code = 'cms:sensitive:list';

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p
WHERE r.role_code = 'ADMIN' AND p.perm_code = 'cms:sensitive:write';

-- ------------------------------------------------------------
-- 4.1 历史回滚权限点（指南要求 cms:article:edit）
--     项目原有写权限码是 cms:article:write；这里补一个语义更精确的
--     edit 权限，绑定管理员与编辑，供回滚接口使用。
-- ------------------------------------------------------------
INSERT INTO sys_permission (perm_code, perm_name, resource_type, parent_id, sort_order)
SELECT 'cms:article:edit', '文章编辑与历史回滚', 'API', 0, 37
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE perm_code = 'cms:article:edit');

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p
WHERE r.role_code = 'ADMIN' AND p.perm_code = 'cms:article:edit';

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p
WHERE r.role_code = 'EDITOR' AND p.perm_code = 'cms:article:edit';

-- ------------------------------------------------------------
-- 5. 自检输出
-- ------------------------------------------------------------
SELECT 'article_ext' AS item, COUNT(*) AS cnt FROM cms_article_ext
UNION ALL
SELECT 'article_history', COUNT(*) FROM cms_article_history
UNION ALL
SELECT 'sensitive_word', COUNT(*) FROM cms_sensitive_word;
