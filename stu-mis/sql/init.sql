-- ============================================================
--  《JAVA 框架技术（一）》实验二  学生信息管理 MIS 系统
--  数据库初始化脚本  sql/init.sql
--  目标库：MySQL 8.0 / 9.x（本机实测 MySQL 9.5.0）
--  字符集：utf8mb4（支持中文与 Emoji）
--  说明：脚本可重复执行（DROP DATABASE + 重建）
--
--  业务载体说明：
--    按课程要求"业务载体应与指导书不同"，本实验的业务主题
--    延续实验一的学生管理（student + class_info），
--    而非指导书中的 EMP 员工管理（emp + dept）。
--    字段对应关系：
--      emp / dept          →  student / class_info
--      empName             →  studentName
--      salary              →  score（综合成绩）
--      hireDate            →  enrollmentDate（入学时间）
--      post（岗位）         →  major（专业）
--      dept_id / 部门名称   →  class_id（数字外键，更规范）
-- ============================================================

DROP DATABASE IF EXISTS ssm_stu_mis;
CREATE DATABASE ssm_stu_mis DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE ssm_stu_mis;

-- ------------------------------------------------------------
-- 1. 班级表 class_info（对应指导书的 dept）
--    实验二拓展项：班级—学生一对多关系的“一”端
-- ------------------------------------------------------------
CREATE TABLE class_info (
    class_id     INT PRIMARY KEY AUTO_INCREMENT   COMMENT '班级编号',
    class_name   VARCHAR(50)  NOT NULL            COMMENT '班级名称',
    teacher_name VARCHAR(50)                      COMMENT '班主任',
    dept_name    VARCHAR(50)                      COMMENT '所属院系',
    create_time  DATE                             COMMENT '建班时间',
    status       TINYINT      DEFAULT 1           COMMENT '状态：1启用 0停用',
    CONSTRAINT uk_class_name UNIQUE (class_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '班级表';

-- ------------------------------------------------------------
-- 2. 学生表 student（对应指导书的 emp）
--    与实验一相比的两点规范化：
--      (1) 去掉冗余的 class_name 字段，统一用 class_id 关联班级；
--      (2) class_id 上建真实外键约束，从数据库层面杜绝孤儿数据。
-- ------------------------------------------------------------
CREATE TABLE student (
    student_id      INT PRIMARY KEY AUTO_INCREMENT  COMMENT '学号',
    student_name    VARCHAR(50)  NOT NULL           COMMENT '姓名',
    gender          CHAR(1)      DEFAULT '男'       COMMENT '性别',
    class_id        INT                             COMMENT '班级编号（外键）',
    major           VARCHAR(50)                     COMMENT '专业',
    score           DECIMAL(10,2)                   COMMENT '综合成绩',
    enrollment_date DATE                            COMMENT '入学时间',
    status          TINYINT      DEFAULT 1          COMMENT '状态：1在读 0毕业',
    CONSTRAINT fk_student_class FOREIGN KEY (class_id)
        REFERENCES class_info (class_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '学生表';

-- 高频模糊查询字段建索引
CREATE INDEX idx_student_name ON student (student_name);
-- 列表页按班级 / 在读状态过滤，建联合索引
CREATE INDEX idx_student_class_status ON student (class_id, status);

-- ------------------------------------------------------------
-- 3. 初始化数据
-- ------------------------------------------------------------
INSERT INTO class_info (class_name, teacher_name, dept_name, create_time, status) VALUES
('软工2301', '王老师', '计算机学院', '2023-09-01', 1),
('计科2302', '李老师', '计算机学院', '2023-09-01', 1),
('网工2301', '张老师', '计算机学院', '2023-09-01', 1),
('软工2302', '赵老师', '计算机学院', '2024-09-01', 1);

-- 前 4 条沿用实验一的数据（张四 status=0，用于验证逻辑删除语义）
INSERT INTO student (student_name, gender, class_id, major, score, enrollment_date, status) VALUES
('张一', '女', 1, '人工智能',          95.00, '2023-09-01', 1),
('张二', '男', 1, '软件工程',          85.00, '2023-09-01', 1),
('张三', '女', 2, '计算机科学与技术',  88.00, '2023-09-01', 1),
('张四', '男', 3, '网络工程',          76.50, '2023-09-01', 0);

-- 补充 8 条，共 12 条：size=5 时恰好 3 页，便于验证分页边界
INSERT INTO student (student_name, gender, class_id, major, score, enrollment_date, status) VALUES
('李明', '男', 1, '软件工程',          91.00, '2023-09-01', 1),
('王芳', '女', 2, '数据科学与大数据',  93.50, '2023-09-01', 1),
('赵磊', '男', 3, '网络安全',          82.00, '2023-09-01', 1),
('陈静', '女', 4, '人工智能',          89.00, '2024-09-01', 1),
('刘洋', '男', 4, '软件工程',          78.50, '2024-09-01', 1),
('孙悦', '女', 2, '计算机科学与技术',  96.00, '2023-09-01', 1),
('周杰', '男', 3, '网络工程',          71.00, '2024-09-01', 0),
('吴敏', '女', 1, '大数据',            87.50, '2023-09-01', 1);

-- ------------------------------------------------------------
-- 4. 验证
-- ------------------------------------------------------------
-- 4.1 数据量
SELECT COUNT(*) AS student_total FROM student;          -- 期望 12
SELECT COUNT(*) AS class_total   FROM class_info;       -- 期望 4

-- 4.2 班级分布（一对多统计）
SELECT c.class_name, c.teacher_name, COUNT(s.student_id) AS student_count
FROM class_info c
         LEFT JOIN student s ON s.class_id = c.class_id AND s.status = 1
GROUP BY c.class_id, c.class_name, c.teacher_name
ORDER BY c.class_id;                                     -- 在读：软工2301=4、计科2302=3、网工2301=1、软工2302=2
                                                         -- 注：张四、周杰 status=0（已毕业），不计入在读统计

-- 4.3 多表联查（学生 + 班级）
SELECT s.student_id, s.student_name, s.score, c.class_name, c.teacher_name
FROM student s
         LEFT JOIN class_info c ON s.class_id = c.class_id
WHERE s.status = 1
ORDER BY s.score DESC;
