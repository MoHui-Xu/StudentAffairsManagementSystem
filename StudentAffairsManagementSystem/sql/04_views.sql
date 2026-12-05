USE student_affairs_management;

CREATE OR REPLACE VIEW v_student_profile AS
SELECT s.student_id,s.student_no,s.student_name,s.gender,s.status AS student_status,
       cg.class_id,cg.class_code,cg.class_name,cg.entry_year,
       m.major_id,m.major_code,m.major_name,c.college_id,c.college_code,c.college_name
FROM student s JOIN class_group cg ON cg.class_id=s.class_id
JOIN major m ON m.major_id=cg.major_id JOIN college c ON c.college_id=m.college_id;

CREATE OR REPLACE VIEW v_offering_detail AS
SELECT o.offering_id,o.offering_code,o.course_id,c.course_code,c.course_name,c.credit,
       o.term_id,t.term_code,t.term_name,t.start_date,t.end_date,o.teacher_id,te.teacher_no,te.teacher_name,
       o.target_class_id,cg.class_code AS target_class_code,cg.class_name AS target_class_name,
       o.capacity,o.status,o.enroll_open_at,o.enroll_close_at,o.drop_deadline,o.created_by_user_id
FROM course_offering o JOIN course c ON c.course_id=o.course_id
JOIN academic_term t ON t.term_id=o.term_id JOIN teacher te ON te.teacher_id=o.teacher_id
LEFT JOIN class_group cg ON cg.class_id=o.target_class_id;

CREATE OR REPLACE VIEW v_student_grade AS
SELECT gr.grade_id,e.enrollment_id,s.student_id,s.student_no,s.student_name,o.offering_id,o.offering_code,
       c.course_id,c.course_code,c.course_name,t.term_id,t.term_code,t.term_name,
       gr.usual_score,gr.exam_score,gr.final_score,gr.published_at
FROM grade_record gr JOIN enrollment e ON e.enrollment_id=gr.enrollment_id
JOIN student s ON s.student_id=e.student_id JOIN course_offering o ON o.offering_id=e.offering_id
JOIN course c ON c.course_id=o.course_id JOIN academic_term t ON t.term_id=o.term_id
WHERE gr.publication_status='PUBLISHED' AND gr.final_score IS NOT NULL;

CREATE OR REPLACE VIEW v_course_statistics AS
SELECT o.offering_id,o.offering_code,o.term_id,c.course_code,c.course_name,
       SUM(CASE WHEN e.status='ACTIVE' THEN 1 ELSE 0 END) AS active_enrollment_count,
       COUNT(DISTINCT CASE WHEN gr.publication_status='PUBLISHED' AND gr.final_score IS NOT NULL THEN e.enrollment_id END) AS published_grade_count,
       AVG(CASE WHEN gr.publication_status='PUBLISHED' THEN gr.final_score END) AS average_final_score,
       SUM(CASE WHEN gr.publication_status='PUBLISHED' AND gr.final_score>=60 THEN 1 ELSE 0 END) AS passed_count,
       CASE WHEN COUNT(CASE WHEN gr.publication_status='PUBLISHED' AND gr.final_score IS NOT NULL THEN 1 END)=0 THEN NULL
            ELSE SUM(CASE WHEN gr.publication_status='PUBLISHED' AND gr.final_score>=60 THEN 1 ELSE 0 END) /
                 COUNT(CASE WHEN gr.publication_status='PUBLISHED' AND gr.final_score IS NOT NULL THEN 1 END) END AS pass_rate
FROM course_offering o JOIN course c ON c.course_id=o.course_id
LEFT JOIN enrollment e ON e.offering_id=o.offering_id
LEFT JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
GROUP BY o.offering_id,o.offering_code,o.term_id,c.course_code,c.course_name;

CREATE OR REPLACE VIEW v_attendance_statistics AS
SELECT s.session_id,s.offering_id,o.offering_code,s.session_date,s.session_no,
       COUNT(ar.attendance_id) AS expected_count,
       SUM(CASE WHEN ar.attendance_status IS NOT NULL THEN 1 ELSE 0 END) AS registered_count,
       SUM(CASE WHEN ar.attendance_status='PRESENT' THEN 1 ELSE 0 END) AS present_count,
       SUM(CASE WHEN ar.attendance_status='LATE' THEN 1 ELSE 0 END) AS late_count,
       SUM(CASE WHEN ar.attendance_status='ABSENT' THEN 1 ELSE 0 END) AS absent_count,
       SUM(CASE WHEN ar.attendance_status='LEAVE' THEN 1 ELSE 0 END) AS leave_count,
       SUM(CASE WHEN ar.attendance_status='ABSENT' THEN 1 ELSE 0 END) / NULLIF(COUNT(ar.attendance_id),0) AS absence_rate
FROM attendance_session s JOIN course_offering o ON o.offering_id=s.offering_id
JOIN attendance_record ar ON ar.session_id=s.session_id
WHERE s.status='COMPLETED'
GROUP BY s.session_id,s.offering_id,o.offering_code,s.session_date,s.session_no;
