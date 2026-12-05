USE student_affairs_management;

-- EXPLAIN 只查看执行计划，不代表真实负载下已证明性能提升。
-- IX01 活动选课按教学班查询；候选索引覆盖 offering_id/status。
EXPLAIN SELECT enrollment_id,student_id FROM enrollment
WHERE offering_id=1 AND status='ACTIVE';

-- IX02 学生学期成绩查询；通过教学班、选课关联和学期过滤。
EXPLAIN SELECT o.term_id,o.offering_id,gr.final_score
FROM course_offering o JOIN enrollment e ON e.offering_id=o.offering_id
JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
WHERE e.student_id=1 AND o.term_id=1 AND gr.publication_status='PUBLISHED';

-- IX03 教学班已完成考勤的日期范围查询。
EXPLAIN SELECT s.session_date,ar.attendance_status
FROM attendance_session s JOIN attendance_record ar ON ar.session_id=s.session_id
WHERE s.offering_id=1 AND s.status='COMPLETED' AND s.session_date BETWEEN '2026-10-01' AND '2026-12-31';

-- 小型演示数据集可能使优化器选择全表扫描；记录实际 key/rows/Extra，再以代表性数据复核。
