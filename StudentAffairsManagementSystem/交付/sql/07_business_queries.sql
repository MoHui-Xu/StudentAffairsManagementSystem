USE student_affairs_management;

-- Navicat 手工查询示例。先按需修改会话变量；应用代码应使用 JDBC 参数绑定。
SET @term_id = 1;
SET @offering_id = 1;
SET @student_id = 1;
SET @teacher_id = 1;

-- Q01 开放选课的教学班及当前剩余名额。
SELECT o.offering_id,c.course_code,c.course_name,t.term_name,o.offering_code,o.capacity,
       COUNT(e.enrollment_id) AS active_count,o.capacity-COUNT(e.enrollment_id) AS seats_left,
       o.enroll_open_at,o.enroll_close_at
FROM course_offering o JOIN course c ON c.course_id=o.course_id
JOIN academic_term t ON t.term_id=o.term_id
LEFT JOIN enrollment e ON e.offering_id=o.offering_id AND e.status='ACTIVE'
WHERE o.status='OPEN' AND CURRENT_TIMESTAMP BETWEEN o.enroll_open_at AND o.enroll_close_at
GROUP BY o.offering_id,c.course_code,c.course_name,t.term_name,o.offering_code,o.capacity,
         o.enroll_open_at,o.enroll_close_at
HAVING COUNT(e.enrollment_id)<o.capacity ORDER BY t.start_date,c.course_code,o.offering_id;

-- Q02 教学班名单和容量使用情况。
SELECT o.offering_id,o.offering_code,o.capacity,
       s.student_no,s.student_name,cl.class_name AS student_class,e.status,e.enrolled_at
FROM course_offering o JOIN enrollment e ON e.offering_id=o.offering_id
JOIN student s ON s.student_id=e.student_id JOIN class_group cl ON cl.class_id=s.class_id
WHERE o.offering_id=@offering_id AND e.status='ACTIVE'
ORDER BY s.student_no;

-- Q03 指定教学班已发布但缺少完整成绩的在读学生（通常应为空）。
SELECT e.enrollment_id,s.student_no,s.student_name,gr.usual_score,gr.exam_score,gr.final_score,
       gr.publication_status
FROM enrollment e JOIN student s ON s.student_id=e.student_id
LEFT JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
WHERE e.offering_id=@offering_id AND e.status='ACTIVE'
  AND (gr.grade_id IS NULL OR gr.publication_status<>'PUBLISHED' OR gr.final_score IS NULL)
ORDER BY s.student_no;

-- Q04 院系、专业、班级和学生数量汇总。
SELECT co.college_id,co.college_name,m.major_id,m.major_name,cl.class_id,cl.class_name,
       COUNT(s.student_id) AS student_count
FROM college co LEFT JOIN major m ON m.college_id=co.college_id
LEFT JOIN class_group cl ON cl.major_id=m.major_id
LEFT JOIN student s ON s.class_id=cl.class_id AND s.status='ACTIVE'
GROUP BY co.college_id,co.college_name,m.major_id,m.major_name,cl.class_id,cl.class_name
ORDER BY co.college_name,m.major_name,cl.class_name;

-- Q05 指定学期课程成绩均分、及格人数和及格率（仅计已发布成绩）。
SELECT c.course_code,c.course_name,COUNT(gr.grade_id) AS published_count,
       ROUND(AVG(gr.final_score),2) AS average_score,
       SUM(gr.final_score>=60) AS passed_count,
       ROUND(100*SUM(gr.final_score>=60)/NULLIF(COUNT(gr.grade_id),0),2) AS pass_rate_percent
FROM course_offering o JOIN course c ON c.course_id=o.course_id
LEFT JOIN enrollment e ON e.offering_id=o.offering_id AND e.status='ACTIVE'
LEFT JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id AND gr.publication_status='PUBLISHED'
WHERE o.term_id=@term_id
GROUP BY c.course_id,c.course_code,c.course_name ORDER BY c.course_code;

-- Q06 教学班学生成绩与班内名次；先计算整个教学班的名次，再筛选学生。
WITH ranked AS (
SELECT o.offering_id,s.student_id,s.student_no,s.student_name,gr.final_score,
         DENSE_RANK() OVER (PARTITION BY o.offering_id ORDER BY gr.final_score DESC) AS class_rank
  FROM course_offering o JOIN enrollment e ON e.offering_id=o.offering_id AND e.status='ACTIVE'
  JOIN student s ON s.student_id=e.student_id
  JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id AND gr.publication_status='PUBLISHED'
  WHERE o.offering_id=@offering_id
)
SELECT * FROM ranked WHERE student_id=@student_id;

-- Q07 学生同学期已发布成绩的课程排名（同分并列）。
WITH ranked AS (
  SELECT o.term_id,o.offering_id,c.course_code,c.course_name,gr.final_score,
         DENSE_RANK() OVER (PARTITION BY o.term_id,o.course_id ORDER BY gr.final_score DESC) AS course_rank
  FROM course_offering o JOIN course c ON c.course_id=o.course_id
  JOIN enrollment e ON e.offering_id=o.offering_id AND e.status='ACTIVE'
  JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id AND gr.publication_status='PUBLISHED'
  WHERE o.term_id=@term_id
)
SELECT * FROM ranked WHERE offering_id=@offering_id ORDER BY course_rank;

-- Q08 学生出勤趋势：按教学班和上课日期统计已完成课次的状态。
SELECT s.session_date,
       SUM(ar.attendance_status='PRESENT') AS present_count,
       SUM(ar.attendance_status='LATE') AS late_count,
       SUM(ar.attendance_status='LEAVE') AS leave_count,
       SUM(ar.attendance_status='ABSENT') AS absent_count
FROM attendance_session s LEFT JOIN attendance_record ar ON ar.session_id=s.session_id
WHERE s.offering_id=@offering_id AND s.status='COMPLETED'
GROUP BY s.session_id,s.session_date ORDER BY s.session_date,s.session_id;

-- Q09 学生逐课次累计旷课次数；仅计算已完成课次的 ABSENT。
SELECT s.session_date,s.session_no,
       SUM(ar.attendance_status='ABSENT') OVER
         (ORDER BY s.session_date,s.session_no,s.session_id ROWS UNBOUNDED PRECEDING) AS cumulative_absences
FROM attendance_session s JOIN attendance_record ar ON ar.session_id=s.session_id
JOIN enrollment e ON e.enrollment_id=ar.enrollment_id
WHERE e.student_id=@student_id AND e.offering_id=@offering_id
  AND e.status='ACTIVE' AND s.status='COMPLETED'
ORDER BY s.session_date,s.session_no,s.session_id;

-- Q10 当前未解除预警总览。
SELECT w.warning_id,w.severity,w.trigger_status,w.handling_status,
       s.student_no,s.student_name,c.course_code,c.course_name,w.threshold_snapshot,w.actual_value,
       w.reason_snapshot,w.triggered_at,w.last_matched_at
FROM warning_record w JOIN enrollment e ON e.enrollment_id=w.enrollment_id
JOIN student s ON s.student_id=e.student_id JOIN course_offering o ON o.offering_id=e.offering_id
JOIN course c ON c.course_id=o.course_id
WHERE w.trigger_status='ACTIVE' ORDER BY w.severity,s.student_no,c.course_code,w.triggered_at;

-- Q11 指定学生的预警及其处理状态。
SELECT w.warning_id,w.severity,w.trigger_status,w.handling_status,
       w.threshold_snapshot,w.actual_value,w.reason_snapshot,w.triggered_at,w.last_matched_at,
       w.resolved_at,w.handled_by_user_id,w.handled_at
FROM warning_record w JOIN enrollment e ON e.enrollment_id=w.enrollment_id
WHERE e.student_id=@student_id ORDER BY w.triggered_at DESC,w.warning_id DESC;

-- Q12 教师名下教学班成绩录入/发布情况。应用必须先验证当前教师身份和授权范围。
SELECT o.offering_id,c.course_code,c.course_name,t.term_name,
       COUNT(e.enrollment_id) AS active_students,
       SUM(gr.grade_id IS NOT NULL) AS grade_rows,
       SUM(gr.publication_status='PUBLISHED') AS published_rows
FROM course_offering o JOIN course c ON c.course_id=o.course_id
JOIN academic_term t ON t.term_id=o.term_id
LEFT JOIN enrollment e ON e.offering_id=o.offering_id AND e.status='ACTIVE'
LEFT JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
WHERE o.teacher_id=@teacher_id
GROUP BY o.offering_id,c.course_code,c.course_name,t.term_name,t.start_date ORDER BY t.start_date,c.course_code;

-- Q13 已退选历史；该记录保留，不应被当作当前选课。
SELECT e.enrollment_id,s.student_no,s.student_name,o.offering_id,c.course_code,c.course_name,
       t.term_name,e.status,e.enrolled_at,e.dropped_at
FROM enrollment e JOIN student s ON s.student_id=e.student_id
JOIN course_offering o ON o.offering_id=e.offering_id JOIN course c ON c.course_id=o.course_id
JOIN academic_term t ON t.term_id=o.term_id
WHERE e.status='DROPPED' AND (@student_id IS NULL OR e.student_id=@student_id)
ORDER BY e.dropped_at DESC,e.enrollment_id DESC;
