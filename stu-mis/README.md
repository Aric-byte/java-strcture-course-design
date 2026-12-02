# 学生信息管理 MIS 系统（SSM 全注解整合）

《JAVA 框架技术（一）》实验二 —— AI 赋能 SSM 框架整合与 MIS 系统开发。

基于 **Spring 5.3.31 + SpringMVC 5.3.31 + MyBatis-Plus 3.5.3.1** 的全注解（零 web.xml）三层架构实现，
提供学生信息管理的 RESTful 接口，并集成参数校验、全局异常、登录拦截、AOP 请求日志与声明式事务。

## 零、业务载体说明

按课程要求「业务载体应与指导书不同」，本项目**延续实验一的学生主题**（`student` + `class_info`），
而非指导书中的 EMP 员工管理（`emp` + `dept`），形成「实验一持久层 → 实验二完整 MIS」的连贯演进。

字段对应关系：

| 指导书（EMP） | 本项目（学生） | 说明 |
| --- | --- | --- |
| `emp` / `empName` | `student` / `studentName` | 业务主体 |
| `dept` / 部门名称 | `class_info` / `classId` | **改为数字外键**，见下 |
| `salary` | `score` | 综合成绩 |
| `hireDate` | `enrollmentDate` | 入学时间 |
| `post` | `major` | 专业 |
| `/emps` | `/students` | RESTful 路径 |
| `/depts` | `/classes` | RESTful 路径 |

**与实验一相比的两点规范化：**

1. 去掉实验一 `student` 表中冗余的 `class_name` 字段，统一用 `class_id` 关联班级，
   避免「改了班级名却忘了同步学生表」的孤儿数据；
2. `class_id` 上建立**真实外键约束**（`FOREIGN KEY ... REFERENCES class_info`），
   引用完整性由数据库兜底，而不是只靠应用层事务。

## 一、技术栈与版本

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 11.0.33（Temurin） | 兼容教材要求的 JDK 8/11 |
| Maven | 3.9.6 | 打包方式 war |
| Spring / SpringMVC | 5.3.31 | IoC、AOP、事务、MVC |
| MyBatis-Plus | 3.5.3.1 | BaseMapper、LambdaQueryWrapper、分页插件 |
| Druid | 1.2.20 | 数据库连接池 |
| MySQL | 9.5.0（服务端） | 初始化脚本见 `sql/init.sql` |
| mysql-connector-j | 9.1.0 | 指导书为 8.0.33，因服务端 9.5 已移除 `mysql_native_password`，升级驱动以支持 `caching_sha2_password` |
| Hibernate Validator | 6.2.5.Final | JSR-303 参数校验 |
| Jackson | 2.15.3 | JSON 序列化，注册 JavaTimeModule 支持 `LocalDate` |
| Log4j | 1.2.17 | 控制台 + 滚动文件日志 |
| Tomcat | 9.0.123 | Servlet 4.0（`javax.servlet`） |
| JUnit | 4.13.2 | 业务层与事务验证测试 |

## 二、目录结构

```
stu-mis
├── pom.xml
├── sql/init.sql                     # 建库建表 + 初始化数据（含外键约束）
├── scripts/api-test.ps1             # 38 条接口冒烟用例
├── docs/
│   ├── api-test-report.md           # 接口测试记录
│   └── dev-standard-checklist.md    # 企业开发规范清单（自检表）
└── src/main/java/com/lab/stu
    ├── config       # ServletContainersInitConfig / SpringConfig / SpringMvcConfig
    ├── controller   # StudentController / ClassInfoController / LoginController
    ├── service      # 接口 + impl（含事务验证方法）
    ├── mapper       # StudentMapper（含 JOIN 分页）/ ClassInfoMapper
    ├── entity       # Student / ClassInfo
    ├── dto          # StudentQueryDTO
    ├── common       # Result / BusinessException / GlobalExceptionHandler
    ├── interceptor  # LoginInterceptor
    └── aspect       # WebLogAspect
```

## 三、快速开始

1. **初始化数据库**

   ```bash
   mysql -uroot -p < sql/init.sql
   ```

   脚本会创建 `ssm_stu_mis` 库、`student`（12 条）与 `class_info`（4 条）两张表。

2. **修改连接信息**：`src/main/resources/jdbc.properties`（本机实验库账号口令，勿用于生产）。

3. **打包**

   ```bash
   mvn clean package -DskipTests
   ```

4. **部署运行**：将 `target/stu-mis.war` 复制到 `%CATALINA_HOME%\webapps`，
   启动 Tomcat 后访问 `http://127.0.0.1:8080/stu-mis`。
   建议为 Tomcat 追加 `-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8`，保证控制台中文日志正常显示。

5. **接口测试**

   ```bash
   powershell -NoProfile -ExecutionPolicy Bypass -File scripts/api-test.ps1
   ```
   脚本会自动登录、遍历 38 条用例，并生成 `docs/api-test-report.md`。

6. **单元测试**

   ```bash
   mvn test
   ```
   共 24 个用例（业务层 20 个 + 事务验证 4 个）。

## 四、接口清单

### 4.1 业务接口（学生）

| 功能 | 方法与路径 | 说明 |
| --- | --- | --- |
| 新增学生 | `POST /students` | JSR-303 校验 + 同班级重名校验，返回 `data` 为新增主键 |
| 修改学生 | `PUT /students` | 必须携带 `studentId`，不存在返回 404 |
| 单条删除 | `DELETE /students/{id}` | 不存在返回 404 |
| 批量删除 | `DELETE /students` | 请求体为 id 数组；空数组 400，ID 全部不存在 404，返回实际删除条数 |
| 单条查询 | `GET /students/{id}` | 不存在返回 404 |
| 列表分页 | `GET /students?page&size&name&gender&classId&status&minScore&maxScore&orderBy` | 多条件动态拼接，`orderBy` 走白名单；结果带班级名称与班主任 |
| 导出 CSV | `GET /students/export?name=&classId=…` | 复用列表筛选条件，UTF-8 BOM + RFC4180 转义，上限 1 万条 |

### 4.2 业务接口（班级）

| 功能 | 方法与路径 | 说明 |
| --- | --- | --- |
| 班级列表 | `GET /classes` | LEFT JOIN 统计各班级在读学生数（一对多拓展） |
| 新增班级 | `POST /classes` | 班级名唯一 |
| 修改班级 | `PUT /classes` | 不存在返回 404 |
| 删除班级 | `DELETE /classes/{id}` | 班级下仍有学生（含已毕业）时返回 400 |

### 4.3 登录相关

| 功能 | 方法与路径 | 说明 |
| --- | --- | --- |
| 登录 | `POST /login` | `{"username":"admin","password":"123456"}`，成功后 Session 保存 loginUser |
| 退出 | `POST /logout` | 失效 Session |
| 当前用户 | `GET /me` | 未登录返回 401 |

排序白名单：`studentId_desc`（默认）、`score_asc`、`score_desc`、
`enrollmentDate_asc`、`enrollmentDate_desc`；传其他值一律 400 —— 排序字段属于 SQL 标识符，
只能用白名单映射，不能用 `${}` 拼接。

统一返回结构：`{"code":200,"message":"success","data":...}`，
HTTP 状态码与 `code` 保持一致（400/401/404/405/500）。

## 五、关键实现说明

- **零 web.xml**：`ServletContainersInitConfig` 继承 `AbstractAnnotationConfigDispatcherServletInitializer`，
  注册 DispatcherServlet 与 `CharacterEncodingFilter`。
- **父子容器划分**：根容器只装载 Service/Mapper/事务，并排除 `@Controller`、`@Aspect` 与配置类；
  `WebLogAspect` 与 Controller 同处 SpringMVC 子容器，否则切面无法代理子容器 Bean。
- **分页插件**：`MybatisPlusInterceptor` + `PaginationInnerInterceptor`，
  `MybatisConfiguration` 开启驼峰映射与 Log4j SQL 日志。
- **列表页一次 JOIN 取回班级信息**：`StudentMapper.selectPageWithClass` 用 `LEFT JOIN` 同时取学生与班级，
  避免「先查学生、再逐个查班级」的 N+1（呼应实验一思考题 3）。
- **事务验证**：`StudentService` 提供 4 个方法覆盖「回滚成功」与「三类事务失效场景」，
  由 `TransactionTest` 断言记录数变化。
- **日志**：Log4j 同时输出控制台与文件（`DailyRollingFileAppender`，按天滚动）。
  日志落在 **Tomcat 启动时的工作目录** 下的 `logs/stu-mis.log`。
- **慢请求告警**：`WebLogAspect` 中耗时 ≥ 500ms 记 `WARN [SLOW]`，阈值可用 `-Dstu.slow.ms=100` 覆盖。

## 六、与实验一的技术延续

| 实验一的知识点 | 在实验二中的落点 |
| --- | --- |
| `@TableLogic(value="1", delval="0")` | `Student.status` 沿用同一语义（1 在读 / 0 毕业） |
| 分页插件 Java 代码注册 | `SpringConfig` 中 `MybatisPlusInterceptor` |
| `MybatisSqlSessionFactoryBuilder` | 由 Spring 的 `SqlSessionFactoryBean` 承担等价职责 |
| 多表联查 `association` / `collection` | 列表页 `LEFT JOIN` + 班级统计查询 |
| N+1 问题 | 列表页一次 JOIN 取回，不分两次查 |
| 参数名大小写敏感 | JSR-303 校验前置，参数名错误在 Controller 层就被拦住 |

## 七、Git 提交规范

提交信息统一使用 `type(scope): subject` 前缀（feat / fix / refactor / test / docs / chore），
按功能点小步提交，便于回溯与代码评审。
