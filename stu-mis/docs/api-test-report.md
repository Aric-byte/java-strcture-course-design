# 学生信息管理 MIS 系统 接口测试记录

- 测试时间：2026-12-02 10:20:26
- 被测地址：http://127.0.0.1:18080/stu-mis
- 测试工具：curl.exe + scripts/api-test.ps1（等价于 ApiFox 用例集）
- 用例总数：38，通过：38，失败：0

| 序号 | 用例说明 | 请求 | 期望 | 实际 | 结果 | 响应摘要 |
| --- | --- | --- | --- | --- | --- | --- |
| 0 | 未登录访问列表（拦截器 401） | `GET /students` | 401 | 401 | PASS | `{"code":401,"message":"未登录或登录已过期，请先登录","data":null}` |
| 1 | 登录成功 | `POST /login` | 200 | 200 | PASS | `{"code":200,"message":"登录成功","data":{"role":"ADMIN","username":"admin"}}` |
| 2 | 登录失败（密码错误） | `POST /login` | 401 | 401 | PASS | `{"code":401,"message":"用户名或密码错误","data":null}` |
| 3 | 单条查询（存在） | `GET /students/1` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"studentId":1,"studentName":"张一","gender":"女","classId":1,"major":"人工智能","score":95.00,"enrollmentDate":"2023-09-01","status":1,"className":null,"teacherName":null}}` |
| 4 | 单条查询（不存在 → 404） | `GET /students/99999` | 404 | 404 | PASS | `{"code":404,"message":"学生不存在，编号：99999","data":null}` |
| 5 | 分页查询第 1 页 size=5 | `GET /students?page=1&size=5` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"records":[{"studentId":12,"studentName":"吴敏","gender":"女","classId":1,"major":"大数据","score":87.50,"enrollmentDate":"2023-09-01","status":1,"className":"软工2301","teacherName":"王老师"},{"studentId":11,"studentName":"周杰","ge …` |
| 6 | 分页查询末页（第 3 页） | `GET /students?page=3&size=5` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"records":[{"studentId":2,"studentName":"张二","gender":"男","classId":1,"major":"软件工程","score":85.00,"enrollmentDate":"2023-09-01","status":1,"className":"软工2301","teacherName":"王老师"},{"studentId":1,"studentName":"张一","gen …` |
| 7 | 分页超尾页（第 99 页，空列表） | `GET /students?page=99&size=5` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"records":[],"total":12,"size":5,"current":99,"pages":3}}` |
| 8 | 分页边界：page=0 → 400 | `GET /students?page=0&size=5` | 400 | 400 | PASS | `{"code":400,"message":"页码必须大于等于 1","data":null}` |
| 9 | 分页边界：size=0 → 400 | `GET /students?page=1&size=0` | 400 | 400 | PASS | `{"code":400,"message":"每页条数必须在 1~100 之间","data":null}` |
| 10 | 分页边界：size=-1 → 400 | `GET /students?page=1&size=-1` | 400 | 400 | PASS | `{"code":400,"message":"每页条数必须在 1~100 之间","data":null}` |
| 11 | 分页边界：size=9999 超上限 → 400 | `GET /students?page=1&size=9999` | 400 | 400 | PASS | `{"code":400,"message":"每页条数必须在 1~100 之间","data":null}` |
| 12 | 多条件：姓名模糊 + 班级 | `GET /students?name=%E5%BC%A0&classId=1&page=1&size=5` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"records":[{"studentId":2,"studentName":"张二","gender":"男","classId":1,"major":"软件工程","score":85.00,"enrollmentDate":"2023-09-01","status":1,"className":"软工2301","teacherName":"王老师"},{"studentId":1,"studentName":"张一","gen …` |
| 13 | 多条件：性别 + 成绩区间 | `GET /students?gender=%E5%A5%B3&minScore=85&maxScore=100&page=1&size=10` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"records":[{"studentId":12,"studentName":"吴敏","gender":"女","classId":1,"major":"大数据","score":87.50,"enrollmentDate":"2023-09-01","status":1,"className":"软工2301","teacherName":"王老师"},{"studentId":10,"studentName":"孙悦","ge …` |
| 14 | 排序：按成绩降序（score_desc） | `GET /students?orderBy=score_desc&page=1&size=5` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"records":[{"studentId":10,"studentName":"孙悦","gender":"女","classId":2,"major":"计算机科学与技术","score":96.00,"enrollmentDate":"2023-09-01","status":1,"className":"计科2302","teacherName":"李老师"},{"studentId":1,"studentName":"张一" …` |
| 15 | 排序：按入学时间升序（enrollmentDate_asc） | `GET /students?orderBy=enrollmentDate_asc&page=1&size=5` | 200 | 200 | PASS | `{"code":200,"message":"success","data":{"records":[{"studentId":1,"studentName":"张一","gender":"女","classId":1,"major":"人工智能","score":95.00,"enrollmentDate":"2023-09-01","status":1,"className":"软工2301","teacherName":"王老师"},{"studentId":2,"studentName":"张二","gen …` |
| 16 | 排序：非法字段（注入串）→ 400 | `GET /students?orderBy=student_id%3Bdrop%20table%20student` | 400 | 400 | PASS | `{"code":400,"message":"不支持的排序方式：student_id;drop table student，可选值：studentId_desc、score_asc、score_desc、enrollmentDate_asc、enrollmentDate_desc","data":null}` |
| 17 | 新增学生（正常） | `POST /students` | 200 | 200 | PASS | `{"code":200,"message":"新增成功","data":20}` |
| 18 | 新增学生（同班级重名 → 业务异常 400） | `POST /students` | 400 | 400 | PASS | `{"code":400,"message":"班级编号【1】下已存在同名学生：接口测试甲","data":null}` |
| 19 | 新增学生（姓名为空 → 参数校验 400） | `POST /students` | 400 | 400 | PASS | `{"code":400,"message":"学生姓名不能为空","data":null}` |
| 20 | 新增学生（成绩为负 → 参数校验 400） | `POST /students` | 400 | 400 | PASS | `{"code":400,"message":"成绩不能为负数","data":null}` |
| 21 | 新增学生（成绩超出 DECIMAL(10,2) 上限 → 400） | `POST /students` | 400 | 400 | PASS | `{"code":400,"message":"成绩不能超过 99999999.99（列类型 DECIMAL(10,2)）","data":null}` |
| 22 | 新增学生（姓名 51 字，超出 @Size(max=50) → 400） | `POST /students` | 400 | 400 | PASS | `{"code":400,"message":"姓名长度不能超过50","data":null}` |
| 23 | 新增学生（JSON 语法错误 → 400） | `POST /students` | 400 | 400 | PASS | `{"code":400,"message":"请求体格式错误，请检查 JSON 语法","data":null}` |
| 24 | 修改学生（正常） | `PUT /students` | 200 | 200 | PASS | `{"code":200,"message":"修改成功","data":null}` |
| 25 | 修改学生（学号不存在 → 404） | `PUT /students` | 404 | 404 | PASS | `{"code":404,"message":"学生不存在，编号：99999","data":null}` |
| 26 | 修改学生（缺少 studentId → 400） | `PUT /students` | 400 | 400 | PASS | `{"code":400,"message":"修改时必须提供学号 studentId","data":null}` |
| 27 | 单条删除（删除第 17 步新增的记录） | `DELETE /students/20` | 200 | 200 | PASS | `{"code":200,"message":"删除成功","data":null}` |
| 28 | 单条删除（不存在 → 404） | `DELETE /students/99999` | 404 | 404 | PASS | `{"code":404,"message":"学生不存在，编号：99999","data":null}` |
| 29 | 批量删除（空数组 → 400） | `DELETE /students` | 400 | 400 | PASS | `{"code":400,"message":"请选择要删除的学生","data":null}` |
| 30 | 批量删除（ID 全部不存在 → 404） | `DELETE /students` | 404 | 404 | PASS | `{"code":404,"message":"所选 2 名学生均不存在，未删除任何数据","data":null}` |
| 31 | 批量删除（正常，删除刚造的两条） | `DELETE /students` | 200 | 200 | PASS | `{"code":200,"message":"批量删除成功，共 2 条","data":2}` |
| 32 | 导出 CSV（检查 BOM 与行数） | `GET /students/export?classId=1` | 200+BOM | 200 | PASS | `BOM=True, 行数=5` |
| 33 | 班级列表 + 在读学生数统计 | `GET /classes` | 200 | 200 | PASS | `{"code":200,"message":"success","data":[{"classId":1,"className":"软工2301","teacherName":"王老师","deptName":"计算机学院","createTime":"2023-09-01","status":1,"studentCount":4},{"classId":2,"className":"计科2302","teacherName":"李老师","deptName":"计算机学院","createTime":"2023- …` |
| 34 | 新增班级（正常） | `POST /classes` | 200 | 200 | PASS | `{"code":200,"message":"新增成功","data":null}` |
| 35 | 新增班级（重名 → 400） | `POST /classes` | 400 | 400 | PASS | `{"code":400,"message":"班级已存在：接口测试班","data":null}` |
| 36 | 删除有学生的班级 → 400（引用检查） | `DELETE /classes/1` | 400 | 400 | PASS | `{"code":400,"message":"该班级下仍有 4 名学生（含已毕业），请先调整学生所属班级","data":null}` |
| 37 | 请求方法不支持（POST /students/1 → 405） | `POST /students/1` | 405 | 405 | PASS | `{"code":405,"message":"不支持的请求方法：POST","data":null}` |
