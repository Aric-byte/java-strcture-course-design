-- ============================================================
--  成员A 增量迁移：两级审核流转 + 审核记录 + 数据权限权限点
--  版本：v1.1   日期：2026-12-03
--  目标库：ssm_cms（MySQL 8.0+ / utf8mb4）
--  说明：脚本可重复执行（IF NOT EXISTS / INSERT ... WHERE NOT EXISTS）
--        先执行 sql/init.sql 建立 v1.0 基线，再执行本脚本
-- ============================================================

USE ssm_cms;

-- ------------------------------------------------------------
-- 1. 审核记录表 cms_audit_record
--    每次状态流转留一条：谁、在什么时候、把文章从什么状态改成了什么状态
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cms_audit_record (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '记录ID',
    article_id    BIGINT       NOT NULL                   COMMENT '文章ID',
    auditor_id    BIGINT       DEFAULT NULL               COMMENT '操作人用户ID',
    auditor_name  VARCHAR(50)  DEFAULT NULL               COMMENT '操作人账号（冗余，便于审计追溯）',
    action        VARCHAR(30)  NOT NULL                   COMMENT '动作：SUBMIT/FIRST_PASS/FIRST_REJECT/FINAL_PASS/FINAL_REJECT/AUDIT_PASS/AUDIT_REJECT/OFFLINE',
    from_status   TINYINT      NOT NULL                   COMMENT '流转前状态',
    to_status     TINYINT      NOT NULL                   COMMENT '流转后状态',
    remark        VARCHAR(255) DEFAULT NULL               COMMENT '审核意见 / 驳回原因',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    KEY idx_audit_article (article_id, id),
    KEY idx_audit_auditor (auditor_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章审核流转记录表';

-- ------------------------------------------------------------
-- 2. 新增两个细粒度权限点（初审 / 终审）
--    复用 sys_permission 表，不新增表结构
-- ------------------------------------------------------------
INSERT INTO sys_permission (perm_code, perm_name, resource_type, parent_id, sort_order)
SELECT 'cms:article:first_audit', '文章初审（通过/驳回）', 'API', 0, 35
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE perm_code = 'cms:article:first_audit');

INSERT INTO sys_permission (perm_code, perm_name, resource_type, parent_id, sort_order)
SELECT 'cms:article:final_audit', '文章终审（终审通过即发布）', 'API', 0, 36
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE perm_code = 'cms:article:final_audit');

-- ------------------------------------------------------------
-- 3. 角色-权限绑定：审核员做初审，管理员可初审+终审（职责分离，管理员兜底）
-- ------------------------------------------------------------
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r, sys_permission p
WHERE r.role_code = 'AUDITOR' AND p.perm_code = 'cms:article:first_audit';

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r, sys_permission p
WHERE r.role_code = 'ADMIN' AND p.perm_code = 'cms:article:first_audit';

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r, sys_permission p
WHERE r.role_code = 'ADMIN' AND p.perm_code = 'cms:article:final_audit';

-- ------------------------------------------------------------
-- 4. 存量数据回填：v1.0 已发布的文章补一条历史审核记录（幂等）
-- ------------------------------------------------------------
INSERT INTO cms_audit_record (article_id, auditor_id, auditor_name, action, from_status, to_status, remark, create_time)
SELECT a.id, a.auditor_id, u.username, 'LEGACY_PASS', 1, 2, 'v1.0 一级审核历史数据回填', COALESCE(a.publish_time, a.update_time)
FROM cms_article a
LEFT JOIN sys_user u ON u.id = a.auditor_id
WHERE a.status = 2
  AND a.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM cms_audit_record r WHERE r.article_id = a.id);

-- ------------------------------------------------------------
-- 5. 自检输出（执行后可肉眼确认）
-- ------------------------------------------------------------
SELECT '权限点' AS item, COUNT(*) AS cnt FROM sys_permission
UNION ALL
SELECT '审核员初审权限', COUNT(*) FROM sys_role_permission rp
    JOIN sys_role r ON r.id = rp.role_id JOIN sys_permission p ON p.id = rp.permission_id
    WHERE r.role_code = 'AUDITOR' AND p.perm_code = 'cms:article:first_audit'
UNION ALL
SELECT '审核记录表行数', COUNT(*) FROM cms_audit_record;
