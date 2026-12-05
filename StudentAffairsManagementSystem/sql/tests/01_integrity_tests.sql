USE student_affairs_management;

-- I01 表结构与对象盘点：应返回 16 张表、5 个视图，并列出已安装触发器/过程。
SELECT table_name FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_type='BASE TABLE' ORDER BY table_name;
SELECT table_name FROM information_schema.views WHERE table_schema=DATABASE() ORDER BY table_name;
SELECT trigger_name,event_object_table,event_manipulation FROM information_schema.triggers
WHERE trigger_schema=DATABASE() ORDER BY event_object_table,trigger_name;
SELECT routine_name,routine_type FROM information_schema.routines
WHERE routine_schema=DATABASE() ORDER BY routine_name;

-- I02 正常重复业务名称可出现在不同父级；本样例查询用于观察其组合键范围。
SELECT major_name,COUNT(DISTINCT college_id) AS parent_colleges
FROM major GROUP BY major_name HAVING COUNT(DISTINCT college_id)>1;

-- I03 正常样例自检：无重复学号、用户名、同班同学号、同教学班重复学生。
SELECT student_no,COUNT(*) n FROM student GROUP BY student_no HAVING n>1;
SELECT username,COUNT(*) n FROM sys_user GROUP BY username HAVING n>1;
SELECT class_id,student_no,COUNT(*) n FROM student GROUP BY class_id,student_no HAVING n>1;
SELECT offering_id,student_id,COUNT(*) n FROM enrollment GROUP BY offering_id,student_id HAVING n>1;

-- I04 预期失败：重复主键；逐条运行。
INSERT INTO college(college_id,college_code,college_name) VALUES(1,'DUP','重复主键测试');

-- I05 预期失败：不存在的院系外键。
INSERT INTO major(college_id,major_code,major_name) VALUES(999999,'FKTEST','外键测试');

-- I06 预期失败：不合规代码格式。
INSERT INTO college(college_code,college_name) VALUES('lower-case','代码格式测试');

-- I07 预期失败：学分为零，违反课程字段范围。
INSERT INTO course(course_code,course_name,credit,status)
VALUES('TST999','测试课程',0,'ACTIVE');

-- I08 预期失败：登录名唯一约束冲突；要求种子账号 demo_student_01 已存在。
INSERT INTO sys_user(username,password_hash,role_id,status)
SELECT 'email_test_user',password_hash,role_id,'ACTIVE'
FROM sys_user WHERE username='demo_student_01';

-- I09 预期失败：成绩明细超出 0–100 及成绩约束范围。
INSERT INTO grade_record(enrollment_id,usual_score,exam_score,entered_by_user_id,publication_status)
SELECT enrollment_id,101,50,1,'DRAFT' FROM enrollment WHERE enrollment_id=1;

-- I10 预期失败：发布时间状态不允许缺少成绩/发布时间，且完整性触发器应拒绝。
INSERT INTO grade_record(enrollment_id,entered_by_user_id,publication_status,published_at)
SELECT enrollment_id,1,'PUBLISHED',CURRENT_TIMESTAMP FROM enrollment WHERE enrollment_id=1;

-- I11 预期失败：引用不存在的课程。若客户端先报告字段/唯一性错误，记录实际错误并修正测试前置条件。
INSERT INTO course_offering(offering_code,course_id,term_id,teacher_id,capacity,status,
                            enroll_open_at,enroll_close_at,drop_deadline,created_by_user_id)
VALUES('TST-NO-COURSE',999999,1,1,10,'DRAFT',CURRENT_TIMESTAMP,
       DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 1 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 2 DAY),1);
