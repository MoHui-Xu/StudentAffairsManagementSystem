USE student_affairs_management;

-- T01 预期失败：学生档案不能绑定教师/管理员角色账户。
INSERT INTO student(student_no,class_id,student_name,user_id)
SELECT 'TST-T01',1,'触发器角色测试',u.user_id FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id
WHERE u.username='demo_admin' AND r.role_code='ADMIN';

-- T02 预期失败：成绩只能关联 ACTIVE 选课；前置要求固定样例已有一条 DROPPED 关系。
INSERT INTO grade_record(enrollment_id,usual_score,exam_score,entered_by_user_id,publication_status)
SELECT e.enrollment_id,70,70,1,'DRAFT' FROM enrollment e WHERE e.status='DROPPED' LIMIT 1;

-- T03 预期失败：考勤行必须属于同一教学班，且仅能为 DRAFT 点名册初始化 NULL 状态。
INSERT INTO attendance_record(session_id,enrollment_id,attendance_status)
SELECT s.session_id,e.enrollment_id,NULL FROM attendance_session s
JOIN enrollment e ON e.offering_id<>s.offering_id AND e.status='ACTIVE' LIMIT 1;

-- T04 预期状态转换：已发布成绩数值变更自动回退 DRAFT；请单独执行并查看目标记录。
UPDATE grade_record SET usual_score=usual_score+1
WHERE grade_id=(SELECT grade_id FROM (SELECT grade_id FROM grade_record WHERE publication_status='PUBLISHED' ORDER BY grade_id LIMIT 1) x);
SELECT grade_id,publication_status,published_at FROM grade_record ORDER BY grade_id;

-- T05 预期失败：不能删除已完成课次的历史考勤。
DELETE ar FROM attendance_record ar JOIN attendance_session s ON s.session_id=ar.session_id
WHERE s.status='COMPLETED' ORDER BY ar.attendance_id LIMIT 1;

-- T06 预期失败：在已有学业历史时，不能退选。优先使用带成绩的活动选课。
UPDATE enrollment SET status='DROPPED',dropped_at=CURRENT_TIMESTAMP
WHERE status='ACTIVE' AND enrollment_id=(
  SELECT enrollment_id FROM (SELECT e.enrollment_id FROM enrollment e JOIN grade_record g ON g.enrollment_id=e.enrollment_id LIMIT 1) x
);

-- T07 预期失败：已有教学历史时禁止修改授课教师。
UPDATE course_offering
SET teacher_id = IF(teacher_id = 1, 2, 1)
WHERE offering_id = (
    SELECT offering_id
    FROM attendance_session
    WHERE status = 'COMPLETED'
    LIMIT 1
);

-- T08 预期失败：警示规则任何阈值/范围变更必须递增 rule_version。
UPDATE warning_rule SET threshold_value=threshold_value+1
WHERE rule_id=(SELECT rule_id FROM (SELECT rule_id FROM warning_rule LIMIT 1) x);

-- T09 状态与快照抽查：DRAFT/取消课次不应被作为已完成考勤统计。
SELECT s.status,ar.attendance_status,COUNT(*) AS row_count
FROM attendance_session s LEFT JOIN attendance_record ar ON ar.session_id=s.session_id
GROUP BY s.status,ar.attendance_status ORDER BY s.status,ar.attendance_status;

-- T10 预期失败：教师绑定的档案账号角色不可改为学生角色。
UPDATE sys_user SET role_id=3 WHERE user_id=2;
