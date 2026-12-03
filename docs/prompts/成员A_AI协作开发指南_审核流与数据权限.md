# 成员 A · AI 协作开发指南（CAS 审核流转 + 行级数据权限）

> **使用说明**：本文件是可直接投喂给任何 AI 编程助手（Copilot / Cursor / Antigravity / Claude / ChatGPT 等）的**自包含上下文与任务规范**。开始开发前，请将本文件内容完整发给 AI，并严格按本规范在独立分支完成编码、单测与过程留痕。

---

## 1. 项目基础上下文（严禁 AI 自由发挥技术栈）

- **代码仓库**：`java-strcture-course-design`（工作目录：`cms-server/`）
- **开发分支**：`feat/audit-and-datascope`（从 `main` 拉取，禁止直接向 `main` 强推）
- **技术栈（非 Spring Boot！禁止引入 Boot 注解或自动装配）**：
  - JDK 17 + Tomcat 11（**必须使用 `jakarta.servlet.*` / `jakarta.validation.*`，严禁 `javax.servlet.*`**）
  - Spring 6.2.1 + SpringMVC（零 `web.xml`，基于 `ServletContainersInitConfig` / `SpringConfig` / `SpringMvcConfig` 全注解配置）
  - MyBatis-Plus 3.5.7（`MybatisSqlSessionFactoryBean` + `PaginationInnerInterceptor` + `BlockAttackInnerInterceptor` + `CmsMetaObjectHandler`）
  - Druid 1.2.23 + MySQL 8.0（数据库 `ssm_cms`，本地账号密码写在 `src/main/resources/jdbc-local.properties`）
  - 单元测试：**JUnit 4**（`@RunWith(SpringRunner.class)` + `@ContextConfiguration(classes = SpringConfig.class)`，**严禁使用 JUnit 5 `org.junit.jupiter.*`**）
- **包结构规范（`com.cms`）**：
  `config` / `common` / `annotation` / `aspect` / `interceptor` / `handler` / `controller` / `service` / `service.impl` / `mapper` / `entity` / `dto` / `vo` / `util`
- **已有核心基础设施（直接复用，勿重复造轮子）**：
  - 统一返回：`Result.ok(data)` / `Result.fail(code, message)`
  - 异常体系：`throw new BusinessException(400/403/404, "...")`，由 `GlobalExceptionHandler` 统一处理
  - 登录上下文：`SecurityContext.get()` 获取当前 `LoginUserVO`（含 `id`、`username`、`roleCodes`、`permCodes`）
  - 接口鉴权：`@RequirePerm("cms:...")`（由 `PermissionAspect` 拦截校验，无权抛 403）
  - 操作日志：`@OpLog(module = "...", action = "...")`（由 `OpLogAspect` 自动落库 `sys_operation_log`）
  - 逻辑删除与审计填充：`deleted` 字段（`@TableLogic`），`createBy`/`updateBy`/`createTime`/`updateTime` 由 `CmsMetaObjectHandler` 自动填充

---

## 2. 本次核心开发任务（成员 A 专属范围）

### 任务 1：增量数据库脚本（严禁直接修改 `sql/init.sql`）
新建 `cms-server/sql/migrations/01_audit_record.sql`（必须幂等可重复执行）：
1. **新增审核流水表 `cms_audit_record`**：
   - 字段建议：`id`（BIGINT 主键自增）、`article_id`（BIGINT 非空，加索引 `idx_audit_article`）、`from_status`（INT，流转前状态）、`to_status`（INT，流转后状态）、`action`（VARCHAR(32)，如 `SUBMIT` / `FIRST_PASS` / `FIRST_REJECT` / `FINAL_PASS` / `FINAL_REJECT` / `OFFLINE`）、`auditor_id`（BIGINT，操作人 ID）、`auditor_name`（VARCHAR(64)，操作人昵称快照）、`remark`（VARCHAR(500)，审核意见/驳回原因）、`create_time`（DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP）。
2. **权限点补充（如需要）**：在 `sys_permission` 中幂等补充两级审核所需权限码（如 `cms:article:first_audit`、`cms:article:final_audit`，并按需关联 `ADMIN` / `AUDITOR` 角色）。

### 任务 2：CAS 乐观锁两级审核状态机 + 审核时间线
1. **升级状态常量 `ArticleStatus`**：
   - `0` 草稿（DRAFT）
   - `1` 待初审（FIRST_PENDING / 原 PENDING）
   - `2` 已发布（PUBLISHED）
   - `3` 初审驳回（FIRST_REJECTED / 原 REJECTED）
   - `4` 已下架（OFFLINE）
   - `5` 待终审（FINAL_PENDING）
   - `6` 终审驳回（FINAL_REJECTED）
   - （注意：需同步评估并兼容现有 36 项接口回归用例与单测，或明确两级审核接口路径）
2. **CAS 并发防重审 SQL**：
   - 在 `CmsArticleMapper.xml` 新增条件更新方法 `updateStatusWithCas`：
     ```sql
     UPDATE cms_article
     SET status = #{newStatus}, auditor_id = #{auditorId}, audit_remark = #{remark},
         publish_time = #{publishTime}, update_by = #{updateBy}, update_time = NOW()
     WHERE id = #{articleId} AND status = #{expectedOldStatus} AND deleted = 0
     ```
   - 若影响行数为 `0`，说明状态已被他人并发修改或当前状态不允许此流转，直接抛 `BusinessException(409, "文章状态已变更，请刷新后重试")`（或 `400`）。
3. **业务规则强化**：
   - **禁止自审**：初审/终审时校验 `article.getAuthorId().equals(current.getId())`，若相等且非特定测试场景则拒绝（`403/400`：“不可审核自己发布的文章”）。
   - **驳回必填原因**：初审/终审驳回时 `remark` 不能为空。
   - **审核流水落库与查询**：每次状态流转调用 `AuditService.record(...)` 写入 `cms_audit_record`；新增 `GET /articles/{id}/audit-records` 返回按时间倒序/正序排列的审核时间线。

### 任务 3：行级数据权限隔离（`@DataScope` + MP `DataPermissionInterceptor`）
1. **自定义注解 `@DataScope`**（放到 `com.cms.annotation.DataScope`）：
   - 属性：`String userColumn() default "author_id"`（可扩展 `deptColumn`）。
2. **实现 `DataScopeHandler`（实现 MP `DataPermissionHandler`）**：
   - 从 `SecurityContext.get()` 获取当前 `LoginUserVO`：
     - 若包含 `ADMIN` 或 `AUDITOR` 角色：放行（返回 `where`，不追加限制）。
     - 若仅为 `EDITOR`（普通编辑）：使用 JSQLParser 构造 `author_id = <currentUserId>` 条件拼接到 `WHERE` 后。
     - 若未登录或上下文为空：安全兜底或仅在标注 `@DataScope` 的业务查询拦截（注意别影响登录前查询和单元测试无上下文时的明确报错/放行边界）。
3. **挂载到 `SpringConfig` 的 `MybatisPlusInterceptor`**：
   - **注意拦截器顺序**：`DataPermissionInterceptor` 必须在 `PaginationInnerInterceptor` 之前加入 `MybatisPlusInterceptor`，否则分页 `COUNT` 与分页 SQL 可能出现条件不一致。
   - **避免循环依赖**：`DataScopeHandler` 中不要在构造器直接注入 Mapper（如需要查库可参考 `ApplicationContextAware` 延迟获取）。
4. **Service 层写操作防越权兜底**：
   - 在 `ArticleServiceImpl.update()` / `submit()` / `delete()` 中，补充校验：非 `ADMIN` 角色时，只能修改/提交/删除 `authorId == currentUser.getId()` 的文章，否则抛 `BusinessException(403, "无权操作他人稿件")`。

### 任务 4：单元测试与回归验证
- 新增 `src/test/java/com/cms/AuditFlowTest.java` 与 `DataScopeTest.java`（使用 JUnit 4）：
  - 测试两级审核完整流转、CAS 并发状态冲突拦截、作者不可自审拦截、审核流水时间线查询；
  - 测试 `EDITOR` 视角下列表行级过滤与越权修改他人文章抛 `403`；
  - 运行 `mvn test` 确保原有 32 项 + 新增单测全部通过。

---

## 3. 物理边界与防冲突约定
- **只新增/修改自己负责域内的文件**：`CmsAuditRecord*`、`AuditController/Service*`、`DataScope*`、`sql/migrations/01_audit_record.sql`、以及审核/权限相关单测。
- **涉及公共文件修改时（`SpringConfig.java`、`ArticleServiceImpl.java`）**：改动尽量收敛、保持最小 diff，提交 PR 前先 `git pull origin main` 合并最新主干并跑通 `mvn test`。
- **过程留痕要求（评分表占 10% 权重）**：请保留你与 AI 交互的关键提问、AI 报错或幻觉的排查过程（例如拦截器顺序、JSQLParser 兼容性问题等），最后汇总到 `docs/04_AI交互与开发过程记录.md`。

---

## 4. 给 AI 的第一条启动指令（可直接复制发送）

> 请先阅读当前项目 `cms-server/pom.xml`、`SpringConfig.java`、`ArticleServiceImpl.java` 和 `ArticleStatus.java`，确认 Spring 6.2 + MP 3.5.7 + Jakarta EE 11 + JUnit 4 的现有规范后，严格按照《成员 A · AI 协作开发指南》分步骤带我实现：
> 1. 先给出 `sql/migrations/01_audit_record.sql`；
> 2. 实现 `CmsAuditRecord` 相关实体、Mapper、Service、Controller 及 CAS 乐观锁状态更新；
> 3. 实现 `@DataScope` + `DataScopeHandler` 并挂载到 `MybatisPlusInterceptor`；
> 4. 编写 JUnit 4 单元测试并运行 `mvn test` 验证全绿。
> 注意：所有包名必须使用 `jakarta.*`，禁止使用 Spring Boot 注解和 JUnit 5。
