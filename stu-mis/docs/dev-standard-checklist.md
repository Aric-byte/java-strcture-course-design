# 企业开发规范清单（自检表）

> 依据双师课堂企业工程师讲解整理，用于本项目开发过程中的逐项自查。
> 对照结果：✅ 已落实；⚠️ 部分落实（本实验条件下受限）；❌ 未落实。

| 序号 | 规范条目 | 本项目落实情况 | 自查 |
| --- | --- | --- | --- |
| 1 | 分层职责边界清晰：Controller 只做参数接收与响应封装，业务判断在 Service，SQL 在 Mapper | Controller 无业务逻辑，重名校验、分页边界校验、排序白名单均下沉到 `StudentServiceImpl` / `ClassInfoServiceImpl` | ✅ |
| 2 | 命名规范：类名大驼峰、方法小驼峰、常量全大写下划线、数据库表/字段小写下划线 | `StudentQueryDTO`、`MAX_PAGE_SIZE`、`student_name` 等全项目统一 | ✅ |
| 3 | 统一返回结构，禁止 Controller 直接返回 Map/String 或裸实体 | 全部接口统一 `Result<T>`（code/message/data） | ✅ |
| 4 | 统一异常处理，禁止把堆栈抛给前端 | `GlobalExceptionHandler` 兜底返回“系统繁忙”，堆栈仅写日志 | ✅ |
| 5 | 参数校验前置：JSR-303 注解 + Controller 校验结果处理 | `@NotBlank/@NotNull/@DecimalMin/@DecimalMax/@Pattern/@Size` + `BindingResult` | ✅ |
| 6 | 禁止 SQL 拼接，一律使用 `#{}` 预编译；动态 SQL 用 Wrapper/`<if>` | 全程 `LambdaQueryWrapper` 与 XML `#{}`，无 `${}` | ✅ |
| 7 | 数据库连接信息外置，代码中不出现明文账号口令 | `jdbc.properties` + `@Value` 注入，源码零硬编码 | ✅ |
| 8 | 事务注解必须显式写 `rollbackFor = Exception.class` | `saveStudent/removeBatch/updateClass/removeClass/saveWithTx` 均显式指定 | ✅ |
| 9 | 事务方法不得在同类内部自调用，不得加在 private 方法上 | 事务方法一律由 Controller 经代理调用；`saveBySelfInvoke` 仅用于反例验证 | ✅ |
| 10 | 日志分级合理：INFO 记录业务关键节点，DEBUG 记录 SQL，ERROR 记录异常 | Log4j：Mapper 包 DEBUG、业务 INFO、异常 ERROR、慢请求 WARN | ✅ |
| 11 | 分层代码必须可测试，Service 不依赖 Servlet API | Service 层无 `HttpServletRequest`，`StudentServiceTest` 直接注入测试 | ✅ |
| 12 | 分页查询必须限制最大页大小，防止恶意大分页 | `MAX_PAGE_SIZE = 100`，越界抛 400 | ✅ |
| 13 | 提交信息规范、小步提交，禁止一次性提交全部代码 | 采用 `feat/fix/test/docs/chore` 前缀，按功能点分批提交 | ✅ |
| 14 | 敏感操作（删除/批量删除）必须二次校验数据存在性并返回明确错误码 | 单删/批量删均校验，空集合与不存在 ID 分别返回 400/404 | ✅ |
| 15 | 引用完整性应由数据库约束保证，不能只靠应用层 | `student.class_id` 建真实外键 `fk_student_class`，删除有学生的班级被 DB 拒绝 | ✅ |
| 16 | 排序、动态列名等 SQL 标识符不得直接拼接，必须白名单校验 | `checkOrderBy` 白名单 + XML `<choose>` 固定列名，注入串返回 400 | ✅ |
| 17 | 生产环境应做接口鉴权与密码加密存储 | 实验环境为演示用固定账号（admin/123456），已在代码注释中标注生产改造点 | ⚠️ |
| 18 | 生产环境应接入链路追踪与监控告警 | 本实验仅日志文件落盘 + 慢请求 WARN，未接入 ELK/Prometheus | ❌ |

## 补充说明

- 第 17、18 条超出本次实验范围（课程未要求接入真实用户体系与监控平台），
  已在 `LoginController` 注释与实验报告“改进建议”中说明改造方向。
- 第 7 条：`jdbc.properties` 中保存的是本机实验库（MySQL 9.5，root/本地口令）连接信息，
  仅用于实验演示；生产环境应改由配置中心或环境变量注入。
- 第 15 条是本项目相对实验一的改进：实验一 `student.class_id` 只做逻辑关联，
  这里补上了真实外键约束，从数据库层面杜绝孤儿数据。
