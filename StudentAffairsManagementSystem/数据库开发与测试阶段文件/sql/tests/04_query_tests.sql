USE student_affairs_management;

-- QV01 基础组织视图。
SELECT * FROM v_student_profile ORDER BY student_no;

-- QV02 开课班视图。
SELECT * FROM v_offering_detail ORDER BY term_code,course_code,offering_code;

-- QV03 成绩统计视图。
SELECT * FROM v_course_statistics ORDER BY term_id,course_code,offering_code;

-- QV04 已发布成绩视图。
SELECT * FROM v_student_grade ORDER BY term_id,course_code,student_no;

-- QV05 已完成课次出勤统计视图。
SELECT * FROM v_attendance_statistics ORDER BY offering_id,session_date,session_no;

-- QV06 固定样例核对：开课班 1 的四条已发布成绩均值 69.40，及格 3 人，及格率 75%。
SELECT COUNT(*) AS published_count,ROUND(AVG(gr.final_score),2) AS average_score,
       SUM(gr.final_score>=60) AS passed_count,
       ROUND(100*SUM(gr.final_score>=60)/COUNT(*),2) AS pass_rate_percent
FROM enrollment e JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
WHERE e.offering_id=1 AND e.status='ACTIVE' AND gr.publication_status='PUBLISHED';

-- QV07 固定样例核对：教学班 1 有 4 个活动选课，前三个已完成课次分别有 1 次缺勤，
-- 学生 S2023001 在这三课中累计 ABSENT=3；课次 4 已取消，不应增加统计。
SELECT s.status,COUNT(*) AS absent_rows
FROM attendance_session s JOIN attendance_record ar ON ar.session_id=s.session_id
WHERE ar.enrollment_id=1 AND ar.attendance_status='ABSENT'
GROUP BY s.status ORDER BY s.status;

-- QV08 退选记录仍保留在选课历史。
SELECT e.enrollment_id,e.status,e.dropped_at,s.student_no,o.offering_code
FROM enrollment e JOIN student s ON s.student_id=e.student_id
JOIN course_offering o ON o.offering_id=e.offering_id
WHERE e.status='DROPPED';
