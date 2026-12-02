-- ============================================================
--  《JAVA 框架技术（一）》课程项目设计
--  企业级 CMS 内容管理系统 —— 六域八表初始化脚本 (v0.1)
--  目标库：MySQL 8.0+ (utf8mb4 / InnoDB)
--  说明：脚本可重复执行（DROP DATABASE + 重建 + 初始种子数据）
-- ============================================================

DROP DATABASE IF EXISTS ssm_cms;
CREATE DATABASE ssm_cms DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE ssm_cms;

-- ------------------------------------------------------------
-- 1. 用户表 sys_user（用户域）
-- ------------------------------------------------------------
CREATE TABLE sys_user (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username      VARCHAR(50)  NOT NULL                   COMMENT '登录账号（唯一）',
    password_hash VARCHAR(255) NOT NULL                   COMMENT 'PBKDF2 加盐密码哈希',
    nickname      VARCHAR(50)  NOT NULL                   COMMENT '用户昵称',
    email         VARCHAR(100) DEFAULT NULL               COMMENT '邮箱',
    status        TINYINT      NOT NULL DEFAULT 1         COMMENT '状态：1正常 0禁用',
    deleted       TINYINT      NOT NULL DEFAULT 0         COMMENT '逻辑删除：0未删 1已删',
    create_by     VARCHAR(50)  DEFAULT 'system'           COMMENT '创建人',
    update_by     VARCHAR(50)  DEFAULT 'system'           COMMENT '更新人',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT uk_sys_user_username UNIQUE (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统用户表';

CREATE INDEX idx_sys_user_status ON sys_user (status, deleted);

-- ------------------------------------------------------------
-- 2. 角色表 sys_role（角色域）
-- ------------------------------------------------------------
CREATE TABLE sys_role (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '角色ID',
    role_code   VARCHAR(50)  NOT NULL                   COMMENT '角色编码（如 ADMIN/EDITOR/AUDITOR）',
    role_name   VARCHAR(50)  NOT NULL                   COMMENT '角色名称',
    remark      VARCHAR(200) DEFAULT NULL               COMMENT '角色说明',
    status      TINYINT      NOT NULL DEFAULT 1         COMMENT '状态：1启用 0停用',
    deleted     TINYINT      NOT NULL DEFAULT 0         COMMENT '逻辑删除：0未删 1已删',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT uk_sys_role_code UNIQUE (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统角色表';

-- ------------------------------------------------------------
-- 3. 权限表 sys_permission（权限域）
-- ------------------------------------------------------------
CREATE TABLE sys_permission (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '权限ID',
    perm_code     VARCHAR(100) NOT NULL                   COMMENT '权限码（如 cms:article:audit）',
    perm_name     VARCHAR(100) NOT NULL                   COMMENT '权限名称',
    resource_type VARCHAR(20)  NOT NULL DEFAULT 'API'     COMMENT '资源类型：MENU/API',
    parent_id     BIGINT       NOT NULL DEFAULT 0         COMMENT '父权限ID（0为顶级）',
    sort_order    INT          NOT NULL DEFAULT 0         COMMENT '排序号',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT uk_sys_perm_code UNIQUE (perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统权限表';

-- ------------------------------------------------------------
-- 4. 用户-角色关联表 sys_user_role（中间表）
-- ------------------------------------------------------------
CREATE TABLE sys_user_role (
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES sys_role (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户角色关联表';

-- ------------------------------------------------------------
-- 5. 角色-权限关联表 sys_role_permission（中间表）
-- ------------------------------------------------------------
CREATE TABLE sys_role_permission (
    role_id       BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_rp_role FOREIGN KEY (role_id) REFERENCES sys_role (id),
    CONSTRAINT fk_rp_perm FOREIGN KEY (permission_id) REFERENCES sys_permission (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色权限关联表';

-- ------------------------------------------------------------
-- 6. 多级内容分类表 cms_category（分类域）
-- ------------------------------------------------------------
CREATE TABLE cms_category (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '分类ID',
    parent_id   BIGINT       NOT NULL DEFAULT 0         COMMENT '父分类ID（0为顶级分类）',
    name        VARCHAR(50)  NOT NULL                   COMMENT '分类名称',
    sort_order  INT          NOT NULL DEFAULT 0         COMMENT '显示排序（升序）',
    status      TINYINT      NOT NULL DEFAULT 1         COMMENT '状态：1启用 0停用',
    deleted     TINYINT      NOT NULL DEFAULT 0         COMMENT '逻辑删除：0未删 1已删',
    create_by   VARCHAR(50)  DEFAULT 'system'           COMMENT '创建人',
    update_by   VARCHAR(50)  DEFAULT 'system'           COMMENT '更新人',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT uk_category_parent_name UNIQUE (parent_id, name, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '内容多级分类表';

CREATE INDEX idx_category_parent_sort ON cms_category (parent_id, sort_order);

-- ------------------------------------------------------------
-- 7. 文章内容表 cms_article（文章域）
-- ------------------------------------------------------------
CREATE TABLE cms_article (
    id           BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '文章ID',
    title        VARCHAR(150) NOT NULL                   COMMENT '文章标题',
    summary      VARCHAR(300) DEFAULT NULL               COMMENT '文章摘要',
    content      LONGTEXT     NOT NULL                   COMMENT '文章正文',
    category_id  BIGINT       NOT NULL                   COMMENT '所属分类ID',
    author_id    BIGINT       NOT NULL                   COMMENT '作者用户ID',
    status       TINYINT      NOT NULL DEFAULT 0         COMMENT '状态：0草稿 1待审核 2已发布 3已驳回 4已下架',
    auditor_id   BIGINT       DEFAULT NULL               COMMENT '审核人用户ID',
    audit_remark VARCHAR(255) DEFAULT NULL               COMMENT '审核意见/驳回原因',
    publish_time DATETIME     DEFAULT NULL               COMMENT '发布时间',
    view_count   INT          NOT NULL DEFAULT 0         COMMENT '浏览次数',
    deleted      TINYINT      NOT NULL DEFAULT 0         COMMENT '逻辑删除：0未删 1已删',
    create_by    VARCHAR(50)  DEFAULT 'system'           COMMENT '创建人',
    update_by    VARCHAR(50)  DEFAULT 'system'           COMMENT '更新人',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT fk_article_category FOREIGN KEY (category_id) REFERENCES cms_category (id),
    CONSTRAINT fk_article_author   FOREIGN KEY (author_id)   REFERENCES sys_user (id),
    CONSTRAINT fk_article_auditor  FOREIGN KEY (auditor_id)  REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章内容表';

CREATE INDEX idx_article_cat_status    ON cms_article (category_id, status, deleted);
CREATE INDEX idx_article_author_status ON cms_article (author_id, status, deleted);
CREATE INDEX idx_article_publish_time  ON cms_article (publish_time);

-- ------------------------------------------------------------
-- 8. 操作日志表 sys_operation_log（日志域）
-- ------------------------------------------------------------
CREATE TABLE sys_operation_log (
    id             BIGINT        PRIMARY KEY AUTO_INCREMENT COMMENT '日志ID',
    operator_id    BIGINT        DEFAULT NULL               COMMENT '操作人ID',
    operator_name  VARCHAR(50)   DEFAULT NULL               COMMENT '操作人账号',
    module         VARCHAR(50)   NOT NULL                   COMMENT '业务模块（如 ARTICLE/CATEGORY/USER）',
    action         VARCHAR(100)  NOT NULL                   COMMENT '操作描述',
    request_method VARCHAR(10)   NOT NULL                   COMMENT 'HTTP 方法',
    request_uri    VARCHAR(200)  NOT NULL                   COMMENT '请求路径',
    request_params VARCHAR(1000) DEFAULT NULL               COMMENT '脱敏后的请求参数摘要',
    cost_ms        INT           NOT NULL DEFAULT 0         COMMENT '耗时（毫秒）',
    success        TINYINT       NOT NULL DEFAULT 1         COMMENT '结果：1成功 0失败',
    error_msg      VARCHAR(500)  DEFAULT NULL               COMMENT '失败原因摘要',
    create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统操作日志表';

CREATE INDEX idx_oplog_time      ON sys_operation_log (create_time);
CREATE INDEX idx_oplog_module_op ON sys_operation_log (module, operator_id);

-- ============================================================
--  初始化种子数据
--  说明：默认演示账号密码均为 123456（PBKDF2WithHmacSHA256 哈希）
-- ============================================================

-- 1. 角色
INSERT INTO sys_role (id, role_code, role_name, remark, status) VALUES
(1, 'ADMIN',   '系统管理员', '拥有系统全部管理、审核与日志权限', 1),
(2, 'EDITOR',  '内容编辑',   '负责文章采编、提交审核与查看分类', 1),
(3, 'AUDITOR', '内容审核员', '负责文章审核通过/驳回与下架',     1);

-- 2. 权限点
INSERT INTO sys_permission (id, perm_code, perm_name, resource_type, parent_id, sort_order) VALUES
(1,  'sys:user:list',        '查询用户列表', 'API', 0, 10),
(2,  'sys:user:manage',      '管理用户与分配角色', 'API', 0, 11),
(3,  'sys:role:manage',      '管理角色与权限', 'API', 0, 12),
(4,  'cms:category:list',    '查询内容分类', 'API', 0, 20),
(5,  'cms:category:manage',  '维护内容分类', 'API', 0, 21),
(6,  'cms:article:list',     '查询文章列表', 'API', 0, 30),
(7,  'cms:article:write',    '新增与编辑文章', 'API', 0, 31),
(8,  'cms:article:audit',    '审核文章（通过/驳回）', 'API', 0, 32),
(9,  'cms:article:publish',  '发布与下架文章', 'API', 0, 33),
(10, 'cms:article:delete',   '删除文章', 'API', 0, 34),
(11, 'sys:log:list',         '查看操作日志', 'API', 0, 40);

-- 3. 角色-权限绑定
-- ADMIN 拥有全部 11 项权限
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),(1,9),(1,10),(1,11);
-- EDITOR：分类查、文章查/写/删
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(2,4),(2,6),(2,7),(2,10);
-- AUDITOR：分类查、文章查/审/发布下架
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(3,4),(3,6),(3,8),(3,9);

-- 4. 初始用户（密码均为 123456，使用固定盐生成的 PBKDF2WithHmacSHA256 哈希，由 PasswordUtil 验证）
INSERT INTO sys_user (id, username, password_hash, nickname, email, status) VALUES
(1, 'admin',   '65536:Y21zLXNlZWQtc2FsdC0wMQ==:bwn4l3YiQAwC7pVLNjIIhAwhHn0ABrcQDsw3cga4uH4=', '超级管理员', 'admin@cms.local',   1),
(2, 'editor1', '65536:Y21zLXNlZWQtc2FsdC0wMQ==:bwn4l3YiQAwC7pVLNjIIhAwhHn0ABrcQDsw3cga4uH4=', '编辑小王',   'editor1@cms.local', 1),
(3, 'auditor1','65536:Y21zLXNlZWQtc2FsdC0wMQ==:bwn4l3YiQAwC7pVLNjIIhAwhHn0ABrcQDsw3cga4uH4=', '审核员小李', 'auditor1@cms.local',1);

-- 5. 用户-角色绑定
INSERT INTO sys_user_role (user_id, role_id) VALUES
(1, 1),
(2, 2),
(3, 3);

-- 6. 多级内容分类（2 级树形示例）
INSERT INTO cms_category (id, parent_id, name, sort_order, status) VALUES
(1, 0, '技术专栏', 1, 1),
(2, 0, '企业动态', 2, 1),
(3, 1, 'Java 后端', 1, 1),
(4, 1, '数据库优化', 2, 1),
(5, 2, '产品公告', 1, 1);

-- 7. 示例文章（覆盖草稿/待审核/已发布状态）
INSERT INTO cms_article (id, title, summary, content, category_id, author_id, status, auditor_id, publish_time, view_count) VALUES
(1, 'SSM 全注解整合与 Tomcat 11 适配实践', '总结 Spring 6 + MyBatis-Plus 3.5 在 Jakarta EE 下的整合要点。', '<p>本文介绍从 Spring 5 升级至 Spring 6 与 Tomcat 11 的关键步骤...</p>', 3, 2, 2, 3, '2026-12-01 10:00:00', 128),
(2, 'MyBatis-Plus 解决 N+1 查询瓶颈的两种方案', '对比循环单查与 XML LEFT JOIN 分页查询的性能差异。', '<p>在文章列表展示分类名和作者名时，应优先使用 LEFT JOIN 一次查出...</p>', 4, 2, 1, NULL, NULL, 0),
(3, 'CMS 内容管理系统 v0.1 架构说明（草稿）', '记录六域八表设计与分阶段迭代计划。', '<p>第一版先完成基础骨架与用户认证闭环...</p>', 5, 1, 0, NULL, NULL, 0);

-- 8. 初始操作日志样本
INSERT INTO sys_operation_log (operator_id, operator_name, module, action, request_method, request_uri, request_params, cost_ms, success) VALUES
(1, 'admin', 'SYSTEM', '初始化 CMS 数据库种子数据', 'INIT', '/sql/init', '{}', 12, 1);
