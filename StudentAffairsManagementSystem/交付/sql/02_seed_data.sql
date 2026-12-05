-- Small fictional teaching dataset. Install 03-06 first for the recommended full setup.
-- Demo BCrypt password for every seeded account: password (change in any non-demo environment).
USE student_affairs_management;
SET time_zone = '+08:00';

INSERT INTO sys_role(role_id,role_code,role_name,description) VALUES
(1,'ADMIN','管理员','演示管理账号'),(2,'TEACHER','教师','演示教师账号'),(3,'STUDENT','学生','演示学生账号');

-- BCrypt $2a$10 known demo hash for plaintext "password"; no cleartext password is stored.
INSERT INTO sys_user(user_id,username,password_hash,role_id,status) VALUES
(1,'demo_admin','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',1,'ACTIVE'),
(2,'demo_teacher_01','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',2,'ACTIVE'),
(3,'demo_teacher_02','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',2,'ACTIVE'),
(4,'demo_teacher_03','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',2,'ACTIVE'),
(5,'demo_teacher_04','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',2,'ACTIVE'),
(11,'demo_student_01','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',3,'ACTIVE'),
(12,'demo_student_02','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',3,'ACTIVE'),
(13,'demo_student_03','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',3,'ACTIVE'),
(14,'demo_student_04','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',3,'ACTIVE'),
(15,'demo_student_05','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',3,'ACTIVE'),
(16,'demo_student_06','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',3,'ACTIVE'),
(17,'demo_student_07','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',3,'ACTIVE');

INSERT INTO college(college_id,college_code,college_name,status) VALUES
(1,'SCI','理学院','ACTIVE'),(2,'ENG','工程学院','ACTIVE');
INSERT INTO major(major_id,college_id,major_code,major_name,status) VALUES
(1,1,'MATH','数学与应用数学','ACTIVE'),(2,1,'STAT','统计学','ACTIVE'),(3,2,'CS','计算机科学与技术','ACTIVE');
INSERT INTO class_group(class_id,major_id,class_code,class_name,entry_year,status) VALUES
(1,1,'MATH-23-A','数学2301班',2023,'ACTIVE'),(2,1,'MATH-23-B','数学2302班',2023,'ACTIVE'),
(3,2,'STAT-24-A','统计2401班',2024,'ACTIVE'),(4,3,'CS-23-A','计科2301班',2023,'ACTIVE');
INSERT INTO student(student_id,student_no,user_id,class_id,student_name,gender,status) VALUES
(1,'S2023001',11,1,'林青','FEMALE','ACTIVE'),(2,'S2023002',12,1,'周明','MALE','ACTIVE'),
(3,'S2023003',13,1,'陈安','UNSPECIFIED','ACTIVE'),(4,'S2023004',14,2,'吴晨','FEMALE','ACTIVE'),
(5,'S2024001',15,3,'许宁','FEMALE','ACTIVE'),(6,'S2024002',16,3,'郑远','MALE','ACTIVE'),
(7,'S2023005',17,4,'方禾','UNSPECIFIED','ACTIVE');
-- Unbound profile with a demo-only, 24-hour one-time registration token digest.
INSERT INTO student(student_id,student_no,user_id,class_id,student_name,gender,status,registration_token_hash,registration_token_issued_at,registration_token_expires_at)
VALUES(8,'S2023006',NULL,4,'唐禾','FEMALE','ACTIVE',SHA2('SAMS-REG-S2023006-DEMO-ONLY',256),CURRENT_TIMESTAMP,DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 24 HOUR));
INSERT INTO teacher(teacher_id,teacher_no,user_id,college_id,teacher_name,title,status) VALUES
(1,'T001',2,1,'李老师','讲师','ACTIVE'),(2,'T002',3,1,'王老师','副教授','ACTIVE'),
(3,'T003',4,2,'赵老师','讲师','ACTIVE'),(4,'T004',5,2,'孙老师','教授','ACTIVE');
INSERT INTO course(course_id,course_code,course_name,credit,status) VALUES
(1,'MATH101','高等数学',4.0,'ACTIVE'),(2,'STAT201','概率论与数理统计',3.5,'ACTIVE'),
(3,'CS101','程序设计基础',3.0,'ACTIVE'),(4,'MATH202','线性代数',3.0,'ACTIVE'),(5,'GEN001','数据库系统概论',3.0,'ACTIVE');
INSERT INTO academic_term(term_id,term_code,term_name,start_date,end_date,status) VALUES
(1,'2026-FALL','2026-2027学年第一学期','2026-09-01','2027-01-31','ACTIVE'),
(2,'2026-SPRING','2025-2026学年第二学期','2026-02-01','2026-06-30','COMPLETED');

INSERT INTO course_offering(offering_id,offering_code,course_id,term_id,teacher_id,target_class_id,capacity,status,enroll_open_at,enroll_close_at,drop_deadline,created_by_user_id) VALUES
(1,'MATH101-26F-01',1,1,1,NULL,6,'OPEN',DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 10 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 90 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 110 DAY),1),
(2,'STAT201-26F-01',2,1,2,3,3,'OPEN',DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 10 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 90 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 110 DAY),1),
(3,'CS101-26F-01',3,1,3,4,4,'OPEN',DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 10 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 90 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 110 DAY),1),
(4,'MATH202-26S-01',4,2,1,NULL,6,'CLOSED','2026-02-01 00:00:00','2026-02-20 23:59:59','2026-02-25 23:59:59',1),
(5,'GEN001-26F-01',5,1,4,NULL,5,'OPEN',DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 10 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 90 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 110 DAY),1),
(6,'CS101-26F-02',3,1,3,4,2,'OPEN',DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 10 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 90 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 110 DAY),1);

INSERT INTO enrollment(enrollment_id,student_id,offering_id,status,enrolled_at,dropped_at) VALUES
(1,1,1,'ACTIVE',CURRENT_TIMESTAMP,NULL),(2,2,1,'ACTIVE',CURRENT_TIMESTAMP,NULL),(3,3,1,'ACTIVE',CURRENT_TIMESTAMP,NULL),(4,4,1,'ACTIVE',CURRENT_TIMESTAMP,NULL),
(5,5,2,'ACTIVE',CURRENT_TIMESTAMP,NULL),(6,6,2,'ACTIVE',CURRENT_TIMESTAMP,NULL),(7,5,5,'ACTIVE',CURRENT_TIMESTAMP,NULL),
(8,1,4,'ACTIVE','2026-02-02 10:00:00',NULL),(9,2,4,'ACTIVE','2026-02-02 10:00:00',NULL),
(10,7,3,'ACTIVE',CURRENT_TIMESTAMP,NULL),(11,8,3,'ACTIVE',CURRENT_TIMESTAMP,NULL),
(12,7,6,'DROPPED','2026-11-10 10:00:00','2026-11-15 10:00:00');

INSERT INTO grade_record(grade_id,enrollment_id,usual_score,exam_score,publication_status,entered_by_user_id,published_at) VALUES
(1,1,55.00,58.00,'PUBLISHED',2,'2026-11-30 10:00:00'),(2,2,72.00,70.00,'PUBLISHED',2,'2026-11-30 10:00:00'),
(3,3,90.00,90.00,'PUBLISHED',2,'2026-11-30 10:00:00'),(4,4,60.00,60.00,'PUBLISHED',2,'2026-11-30 10:00:00'),
(5,5,80.00,82.00,'PUBLISHED',3,'2026-11-30 10:00:00'),(6,6,80.00,82.00,'PUBLISHED',3,'2026-11-30 10:00:00'),
(7,10,78.00,NULL,'DRAFT',4,NULL),(8,8,88.00,90.00,'PUBLISHED',2,'2026-06-20 10:00:00'),(9,9,60.00,58.00,'PUBLISHED',2,'2026-06-20 10:00:00');

INSERT INTO attendance_session(session_id,offering_id,session_date,session_no,status,created_by_user_id) VALUES
(1,1,'2026-10-10',1,'DRAFT',2),(2,1,'2026-10-17',1,'DRAFT',2),(3,1,'2026-10-24',1,'DRAFT',2),
(4,1,'2026-10-31',1,'DRAFT',2),(5,1,'2026-11-07',1,'DRAFT',2),
(6,2,'2026-10-12',1,'DRAFT',3),(7,2,'2026-10-19',1,'DRAFT',3),
(8,1,'2026-11-14',1,'DRAFT',2),(9,1,'2026-11-21',1,'DRAFT',2);

-- Snapshot every ACTIVE enrollment as NULL before recording any status.
INSERT INTO attendance_record(session_id,enrollment_id) VALUES
(1,1),(1,2),(1,3),(1,4),(2,1),(2,2),(2,3),(2,4),(3,1),(3,2),(3,3),(3,4),
(4,1),(4,2),(4,3),(4,4),(5,1),(5,2),(5,3),(5,4),(6,5),(6,6),(7,5),(7,6),
(8,1),(8,2),(8,3),(8,4),(9,1),(9,2),(9,3),(9,4);
UPDATE attendance_record SET attendance_status='ABSENT',recorded_by_user_id=2,recorded_at='2026-10-10 09:00:00' WHERE session_id=1 AND enrollment_id=1;
UPDATE attendance_record SET attendance_status='PRESENT',recorded_by_user_id=2,recorded_at='2026-10-10 09:00:00' WHERE session_id=1 AND enrollment_id IN (2,3,4);
UPDATE attendance_record SET attendance_status='ABSENT',recorded_by_user_id=2,recorded_at='2026-10-17 09:00:00' WHERE session_id=2 AND enrollment_id=1;
UPDATE attendance_record SET attendance_status='PRESENT',recorded_by_user_id=2,recorded_at='2026-10-17 09:00:00' WHERE session_id=2 AND enrollment_id IN (2,3);
UPDATE attendance_record SET attendance_status='LATE',recorded_by_user_id=2,recorded_at='2026-10-17 09:00:00' WHERE session_id=2 AND enrollment_id=4;
UPDATE attendance_record SET attendance_status='ABSENT',recorded_by_user_id=2,recorded_at='2026-10-24 09:00:00' WHERE session_id=3 AND enrollment_id=1;
UPDATE attendance_record SET attendance_status='PRESENT',recorded_by_user_id=2,recorded_at='2026-10-24 09:00:00' WHERE session_id=3 AND enrollment_id IN (2,3);
UPDATE attendance_record SET attendance_status='LEAVE',recorded_by_user_id=2,recorded_at='2026-10-24 09:00:00' WHERE session_id=3 AND enrollment_id=4;
UPDATE attendance_record SET attendance_status='PRESENT',recorded_by_user_id=2,recorded_at='2026-10-31 09:00:00' WHERE session_id=4 AND enrollment_id IN (1,2,3,4);
UPDATE attendance_record SET attendance_status='PRESENT',recorded_by_user_id=3,recorded_at='2026-10-12 09:00:00' WHERE session_id=6 AND enrollment_id=5;
UPDATE attendance_record SET attendance_status='ABSENT',recorded_by_user_id=3,recorded_at='2026-10-12 09:00:00' WHERE session_id=6 AND enrollment_id=6;
UPDATE attendance_record SET attendance_status='PRESENT',recorded_by_user_id=3,recorded_at='2026-10-19 09:00:00' WHERE session_id=7 AND enrollment_id IN (5,6);
UPDATE attendance_session SET status='COMPLETED',completed_at='2026-10-10 10:00:00' WHERE session_id=1;
UPDATE attendance_session SET status='COMPLETED',completed_at='2026-10-17 10:00:00' WHERE session_id=2;
UPDATE attendance_session SET status='COMPLETED',completed_at='2026-10-24 10:00:00' WHERE session_id=3;
UPDATE attendance_session SET status='CANCELLED',cancelled_at='2026-11-01 09:00:00' WHERE session_id=4;
UPDATE attendance_session SET status='COMPLETED',completed_at='2026-10-12 10:00:00' WHERE session_id=6;
UPDATE attendance_session SET status='COMPLETED',completed_at='2026-10-19 10:00:00' WHERE session_id=7;
-- Session 5, 8, 9 intentionally remain DRAFT (complete roster on 5; empty states on 8/9).

INSERT INTO warning_rule(rule_id,rule_code,rule_name,warning_type,scope_type,course_id,threshold_value,rule_version,severity,enabled,effective_from,effective_to) VALUES
(1,'GRADE_LT_60','总评低于60分','GRADE_BELOW','GLOBAL',NULL,60.00,1,'HIGH',1,'2026-01-01 00:00:00',NULL),
(2,'ABSENCE_GE_3','累计缺勤达到3次','ABSENCE_COUNT','GLOBAL',NULL,3.00,1,'MEDIUM',1,'2026-01-01 00:00:00',NULL),
(3,'CS_GRADE_LT_70','程序设计成绩预警','GRADE_BELOW','COURSE',3,70.00,1,'HIGH',1,'2026-01-01 00:00:00',NULL);
-- warning_record is intentionally populated by sp_refresh_academic_warnings, not copied here.
