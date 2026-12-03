# 成员 B · AI 协作开发指南（垂直拆表 + AOP 历史快照回滚 + DFA 敏感词）

> **使用说明**：本文件是可直接投喂给任何 AI 编程助手（Copilot / Cursor / Antigravity / Claude / ChatGPT 等）的**自包含上下文与任务规范**。开始开发前，请将本文件内容完整发给 AI，并严格按本规范在独立分支完成编码、单测与过程留痕。

---

## 1. 项目基础上下文（严禁 AI 自由发挥技术栈）

- **代码仓库**：`java-strcture-course-design`（工作目录：`cms-server/`）
- **开发分支**：`feat/ext-history-dfa`（从 `main` 拉取，禁止直接向 `main` 强推）
- **技术栈（非 Spring Boot！禁止引入 Boot 注解或自动装配）**：
  - JDK 17 + Tomcat 11（**必须使用 `jakarta.servlet.*` / `jakarta.validation.*`，严禁 `javax.servlet.*`**）
  - Spring 6.2.1 + SpringMVC（零 `web.xml`，基于 `ServletContainersInitConfig` / `SpringConfig` / `SpringMvcConfig` 全注解配置）
  - MyBatis-Plus 3.5.7（`MybatisSqlSessionFactoryBean` + `PaginationInnerInterceptor` + `BlockAttackInnerInterceptor` + `CmsMetaObjectHandler`）
  - Druid 1.2.23 + MySQL 8.0（数据库 `ssm_cms`，本地账号密码写在 `src/main/resources/jdbc-local.properties`）
  - 单元测试：**JUnit 4**（`@RunWith(SpringRunner.class)` + `@ContextConfiguration(classes = SpringConfig.class)`，**严禁使用 JUnit 5 `org.junit.jupiter.*`**）
- **包结构规范（`com.cms`）**：
  `config` / `common` / `annotation` / `aspect` / `interceptor` / `controller` / `service` / `service.impl` / `mapper` / `entity` / `dto` / `vo` / `util`
- **已有核心基础设施（直接复用，勿重复造轮子）**：
  - 统一返回：`Result.ok(data)` / `Result.fail(code, message)`
  - 异常体系：`throw new BusinessException(400/403/404, "...")`，由 `GlobalExceptionHandler` 统一处理
  - 登录上下文：`SecurityContext.get()` 获取当前 `LoginUserVO`
  - 接口鉴权：`@RequirePerm("cms:...")`（由 `PermissionAspect` 拦截校验，无权抛 403）
  - 操作日志：`@OpLog(module = "...", action = "...")`（由 `OpLogAspect` 自动落库 `sys_operation_log`）
  - XSS 清洗：`XssUtil.clean(...)`（位于 `com.cms.util`）
  - **Spring 父子容器重要约束**：`SpringConfig` 扫描排除了 `@Controller`、`@ControllerAdvice` 和 `@Aspect`；切面类（`@Aspect`）必须放在 `com.cms.aspect` 下由 `SpringMvcConfig` 扫描，若拦截 Service 层 Bean 需注意代理作用域（或放在根容器并确保 `@EnableAspectJAutoProxy(proxyTargetClass = true)` 开启）。

---

## 2. 本次核心开发任务（成员 B 专属范围）

### 任务 1：增量数据库脚本（严禁直接修改 `sql/init.sql`）
新建 `cms-server/sql/migrations/02_ext_history_dfa.sql`（必须幂等可重复执行）：
1. **文章正文垂直拆分表 `cms_article_ext`**：
   - 字段：`article_id`（BIGINT 主键，关联 `cms_article.id`）、`content_html`（LONGTEXT 富文本正文）、`update_time`（DATETIME）。
   - 附带数据迁移语句：将现有 `cms_article.content` 幂等迁移进 `cms_article_ext`（`INSERT IGNORE INTO cms_article_ext ...`），保留兼容性过渡期（先不急着立刻 `DROP COLUMN content`，等联调确认无误后再统一清理或仅在列表 SQL 中不查 `content`）。
2. **文章历史版本快照表 `cms_article_history`**：
   - 字段：`id`（BIGINT 主键自增）、`article_id`（BIGINT 非空，加索引 `idx_history_article`）、`version`（INT 非空，版本号从 1 递增）、`title_snapshot`（VARCHAR(200)）、`summary_snapshot`（VARCHAR(500)）、`content_snapshot`（LONGTEXT）、`operator_id`（BIGINT）、`operator_name`（VARCHAR(64)）、`change_reason`（VARCHAR(255)）、`create_time`（DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP）。
3. **敏感词库表 `cms_sensitive_word`**：
   - 字段：`id`（BIGINT 主键自增）、`word`（VARCHAR(100) UNIQUE 非空）、`replace_word`（VARCHAR(50) DEFAULT '***'）、`status`（TINYINT DEFAULT 1，1启用/0停用）、`deleted`（TINYINT DEFAULT 0）、`create_by` / `update_by` / `create_time` / `update_time`（配合 MP 自动填充）。
   - 预置 5~10 条演示用敏感词种子数据（`INSERT IGNORE`）。

### 任务 2：文章 1:1 垂直分表与列表查询性能优化
1. 新增 `CmsArticleExt` 实体与 `CmsArticleExtMapper`（`article_id` 为 `@TableId(type = IdType.INPUT)`）。
2. **列表不扫大字段**：核查 `CmsArticleMapper.xml` 的 `selectArticlePage`，确保列表查询只选轻量字段，不查正文大字段；`selectArticleDetail` 则 `LEFT JOIN cms_article_ext`（或查扩展表）回填完整正文。
3. **新增/编辑双写**：保存文章时同步写入/更新 `cms_article_ext`（需在 `@Transactional` 事务内执行）。
4. **量化对比验证**：在测试类中补充“优化前（循环回表 / 带大字段）vs 优化后（`LEFT JOIN` + 垂直拆表）”的 SQL 执行次数与耗时对比日志，供结题报告使用。

### 任务 3：AOP 历史版本快照与一键回滚（`@HistorySnapshot`）
1. **自定义注解 `@HistorySnapshot`**（放到 `com.cms.annotation`）：可配置 `String reason() default "编辑更新"`。
2. **切面 `HistorySnapshotAspect`**：
   - 在文章修改（`ArticleServiceImpl.update`）或回滚前，查出当前数据库中的旧 `CmsArticle` + `CmsArticleExt`，计算 `max(version) + 1`，写入 `cms_article_history`。
   - **规范要求**：严禁使用 `System.out/err`，统一使用项目日志组件；切勿只硬编码反射 `getArticleId()`，优先直接解析方法参数（如 `(Long id, ...)`）确保稳健。
   - **AOP 代理校验**：因为切面拦截的是 Service 层方法（`ArticleServiceImpl` 在 `SpringConfig` 根容器中），请确认 `SpringConfig` 上启用了 `@EnableAspectJAutoProxy(proxyTargetClass = true)` 或切面能被正确织入！
3. **历史版本查询与回滚接口（`ArticleHistoryController`）**：
   - `GET /articles/{id}/history`：分页或列表返回该文章的历史版本（列表不返回大段 `content_snapshot` 预览或按需截断）。
   - `GET /articles/{id}/history/{historyId}`：查看某历史版本完整快照详情。
   - `POST /articles/{id}/rollback/{historyId}`：标注 `@RequirePerm("cms:article:edit")` 与 `@OpLog`，将指定历史版本的标题/摘要/正文回写到当前文章（回滚前同样先留存当前版本快照，防止误操作丢失）。

### 任务 4：DFA 敏感词过滤器 + 热刷新
1. **实现 `SensitiveWordFilter`（位于 `com.cms.util`，实现 `InitializingBean`）**：
   - 启动时从 `cms_sensitive_word` 加载所有 `status=1 AND deleted=0` 的词条，构建 Trie 树（前缀树）。
   - 提供 `findMatchedWords(String text)`（检测命中的敏感词集合）与 `filter(String text)`（$O(n)$ 最长匹配优先替换）。
   - 提供线程安全的 `reload()` 热刷新方法（重建 `volatile` 根节点引用）。
2. **敏感词后台管理（`SensitiveWordController` / `Service`）**：
   - 增、删、启停、分页查询敏感词（标 `@RequirePerm` 与 `@OpLog`）；每次变更后自动调用 `sensitiveWordFilter.reload()`。
3. **接入文章合规流程**：
   - 在文章创建/编辑保存时，经 `XssUtil.clean(...)` 清洗后，再通过 `SensitiveWordFilter` 处理（可按策略：保存草稿自动替换或提示，提交审核时若命中敏感词可拦截或返回命中词提示）。

### 任务 5：单元测试
- 新增 `src/test/java/com/cms/HistorySnapshotTest.java` 与 `SensitiveWordFilterTest.java`（使用 **JUnit 4**）：
  - 验证修改文章前自动生成 `v1/v2` 快照、回滚后内容恢复且保留回滚前快照；
  - 验证 Trie 树最长匹配替换、增删词后 `reload()` 热生效；
  - 验证 `mvn test` 原有 32 项 + 新增单测全部通过。

---

## 3. 物理边界与防冲突约定
- **只新增/修改自己负责域内的文件**：`CmsArticleExt*`、`CmsArticleHistory*`、`CmsSensitiveWord*`、`HistorySnapshot*`、`SensitiveWordFilter*`、`ArticleHistoryController`、`SensitiveWordController`、`sql/migrations/02_ext_history_dfa.sql` 及对应单测。
- **涉及公共文件修改时（`SpringConfig.java`、`ArticleServiceImpl.java`）**：改动尽量收敛，提交 PR 前先 `git pull origin main` 合并最新主干并跑通 `mvn test`。
- **过程留痕要求（评分表占 10% 权重）**：保留与 AI 协作调试的过程记录（例如 Spring 父子容器下 Service AOP 失效排查、Trie 树边界用例调试），最后汇总到 `docs/04_AI交互与开发过程记录.md`。

---

## 4. 给 AI 的第一条启动指令（可直接复制发送）

> 请先阅读当前项目 `cms-server/pom.xml`、`SpringConfig.java`、`SpringMvcConfig.java`、`ArticleServiceImpl.java` 和 `CmsArticleMapper.xml`，确认 Spring 6.2 + MP 3.5.7 + Jakarta EE 11 + JUnit 4 的现有规范后，严格按照《成员 B · AI 协作开发指南》分步骤带我实现：
> 1. 先给出 `sql/migrations/02_ext_history_dfa.sql`；
> 2. 实现 `CmsArticleExt` 垂直拆表与双写逻辑；
> 3. 实现 `@HistorySnapshot` 切面（注意 Spring 根容器 Service 层 AOP 代理配置）及 `ArticleHistoryController` 回滚接口；
> 4. 实现 `SensitiveWordFilter`（DFA Trie 树 + 热刷新）与 `SensitiveWordController`，并接入文章保存校验；
> 5. 编写 JUnit 4 单元测试并运行 `mvn test` 验证全绿。
> 注意：所有包名必须使用 `jakarta.*`，禁止使用 Spring Boot 注解和 JUnit 5。
