-- Student Affairs Management System | DB-Design V1.1
-- MySQL 8.0.16+, InnoDB, utf8mb4_0900_ai_ci, Asia/Shanghai session time.
-- Run against a clean server/database. This script intentionally does not DROP anything.
CREATE DATABASE student_affairs_management CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE student_affairs_management;

CREATE TABLE sys_role (
  role_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  role_code VARCHAR(20) NOT NULL,
  role_name VARCHAR(40) NOT NULL,
  description VARCHAR(255) NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (role_id), UNIQUE KEY uk_sys_role_code (role_code),
  CONSTRAINT ck_sys_role_code CHECK (BINARY role_code IN ('ADMIN','TEACHER','STUDENT'))
) ENGINE=InnoDB COMMENT='Fixed application roles';

CREATE TABLE sys_user (
  user_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  username VARCHAR(50) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role_id BIGINT UNSIGNED NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id), UNIQUE KEY uk_sys_user_username (username),
  CONSTRAINT fk_sys_user_role FOREIGN KEY (role_id) REFERENCES sys_role(role_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_sys_user_status CHECK (BINARY status IN ('ACTIVE','LOCKED','DISABLED'))
) ENGINE=InnoDB COMMENT='Login accounts; password_hash must be BCrypt';

CREATE TABLE college (
  college_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  college_code VARCHAR(32) NOT NULL,
  college_name VARCHAR(100) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (college_id), UNIQUE KEY uk_college_code (college_code),
  CONSTRAINT ck_college_status CHECK (BINARY status IN ('ACTIVE','INACTIVE'))
) ENGINE=InnoDB COMMENT='Top-level organization';

CREATE TABLE major (
  major_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  college_id BIGINT UNSIGNED NOT NULL,
  major_code VARCHAR(32) NOT NULL,
  major_name VARCHAR(100) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (major_id), UNIQUE KEY uk_major_college_code (college_id,major_code),
  CONSTRAINT fk_major_college FOREIGN KEY (college_id) REFERENCES college(college_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_major_status CHECK (BINARY status IN ('ACTIVE','INACTIVE'))
) ENGINE=InnoDB COMMENT='Major code unique within college';

CREATE TABLE class_group (
  class_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  major_id BIGINT UNSIGNED NOT NULL,
  class_code VARCHAR(32) NOT NULL,
  class_name VARCHAR(100) NOT NULL,
  entry_year SMALLINT UNSIGNED NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (class_id), UNIQUE KEY uk_class_major_code (major_id,class_code),
  CONSTRAINT fk_class_major FOREIGN KEY (major_id) REFERENCES major(major_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_class_entry_year CHECK (entry_year BETWEEN 1900 AND 2155),
  CONSTRAINT ck_class_status CHECK (BINARY status IN ('ACTIVE','INACTIVE'))
) ENGINE=InnoDB COMMENT='Class code unique within major';

CREATE TABLE student (
  student_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  student_no VARCHAR(32) NOT NULL,
  user_id BIGINT UNSIGNED NULL,
  class_id BIGINT UNSIGNED NOT NULL,
  student_name VARCHAR(80) NOT NULL,
  gender VARCHAR(16) NOT NULL DEFAULT 'UNSPECIFIED',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  registration_token_hash CHAR(64) NULL,
  registration_token_issued_at DATETIME(0) NULL,
  registration_token_expires_at DATETIME(0) NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (student_id), UNIQUE KEY uk_student_no (student_no), UNIQUE KEY uk_student_user (user_id), UNIQUE KEY uk_student_token_hash (registration_token_hash),
  CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES class_group(class_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_student_gender CHECK (BINARY gender IN ('FEMALE','MALE','UNSPECIFIED')),
  CONSTRAINT ck_student_status CHECK (BINARY status IN ('ACTIVE','INACTIVE','GRADUATED')),
  CONSTRAINT ck_student_token_pair CHECK ((registration_token_hash IS NULL AND registration_token_expires_at IS NULL) OR (registration_token_hash IS NOT NULL AND user_id IS NULL AND registration_token_issued_at IS NOT NULL AND registration_token_expires_at IS NOT NULL AND registration_token_expires_at > registration_token_issued_at))
) ENGINE=InnoDB COMMENT='Student profile and one-time registration digest';

CREATE TABLE teacher (
  teacher_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  teacher_no VARCHAR(32) NOT NULL,
  user_id BIGINT UNSIGNED NULL,
  college_id BIGINT UNSIGNED NULL,
  teacher_name VARCHAR(80) NOT NULL,
  title VARCHAR(40) NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (teacher_id), UNIQUE KEY uk_teacher_no (teacher_no), UNIQUE KEY uk_teacher_user (user_id),
  CONSTRAINT fk_teacher_user FOREIGN KEY (user_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_teacher_college FOREIGN KEY (college_id) REFERENCES college(college_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_teacher_status CHECK (BINARY status IN ('ACTIVE','INACTIVE'))
) ENGINE=InnoDB COMMENT='Teacher profile';

CREATE TABLE course (
  course_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  course_code VARCHAR(32) NOT NULL,
  course_name VARCHAR(100) NOT NULL,
  credit DECIMAL(4,1) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (course_id), UNIQUE KEY uk_course_code (course_code),
  CONSTRAINT ck_course_credit CHECK (credit > 0 AND credit <= 99.9),
  CONSTRAINT ck_course_status CHECK (BINARY status IN ('ACTIVE','INACTIVE'))
) ENGINE=InnoDB COMMENT='Course catalog';

CREATE TABLE academic_term (
  term_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  term_code VARCHAR(32) NOT NULL,
  term_name VARCHAR(80) NOT NULL,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PLANNED',
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (term_id), UNIQUE KEY uk_academic_term_code (term_code),
  CONSTRAINT ck_term_dates CHECK (start_date < end_date),
  CONSTRAINT ck_term_status CHECK (BINARY status IN ('PLANNED','ACTIVE','COMPLETED'))
) ENGINE=InnoDB COMMENT='Academic term';

CREATE TABLE course_offering (
  offering_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  offering_code VARCHAR(32) NOT NULL,
  course_id BIGINT UNSIGNED NOT NULL,
  term_id BIGINT UNSIGNED NOT NULL,
  teacher_id BIGINT UNSIGNED NOT NULL,
  target_class_id BIGINT UNSIGNED NULL,
  capacity INT UNSIGNED NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  enroll_open_at DATETIME(0) NOT NULL,
  enroll_close_at DATETIME(0) NOT NULL,
  drop_deadline DATETIME(0) NOT NULL,
  created_by_user_id BIGINT UNSIGNED NOT NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (offering_id), UNIQUE KEY uk_offering_code (offering_code),
  CONSTRAINT fk_offering_course FOREIGN KEY (course_id) REFERENCES course(course_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_offering_term FOREIGN KEY (term_id) REFERENCES academic_term(term_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_offering_teacher FOREIGN KEY (teacher_id) REFERENCES teacher(teacher_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_offering_class FOREIGN KEY (target_class_id) REFERENCES class_group(class_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_offering_creator FOREIGN KEY (created_by_user_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_offering_capacity CHECK (capacity > 0),
  CONSTRAINT ck_offering_window CHECK (enroll_open_at <= enroll_close_at AND enroll_close_at <= drop_deadline),
  CONSTRAINT ck_offering_status CHECK (BINARY status IN ('DRAFT','OPEN','CLOSED','CANCELLED'))
) ENGINE=InnoDB COMMENT='One course, term and teacher per offering; combination is not unique';

CREATE TABLE enrollment (
  enrollment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  student_id BIGINT UNSIGNED NOT NULL,
  offering_id BIGINT UNSIGNED NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  enrolled_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  dropped_at DATETIME(0) NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (enrollment_id), UNIQUE KEY uk_enrollment_student_offering (student_id,offering_id),
  CONSTRAINT fk_enrollment_student FOREIGN KEY (student_id) REFERENCES student(student_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_enrollment_offering FOREIGN KEY (offering_id) REFERENCES course_offering(offering_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_enrollment_status CHECK (BINARY status IN ('ACTIVE','DROPPED')),
  CONSTRAINT ck_enrollment_times CHECK ((status='ACTIVE' AND dropped_at IS NULL) OR (status='DROPPED' AND dropped_at IS NOT NULL))
) ENGINE=InnoDB COMMENT='Current enrollment relationship; re-enrollment reuses row';

CREATE TABLE grade_record (
  grade_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  enrollment_id BIGINT UNSIGNED NOT NULL,
  usual_score DECIMAL(5,2) NULL,
  exam_score DECIMAL(5,2) NULL,
  final_score DECIMAL(5,2) GENERATED ALWAYS AS (CASE WHEN usual_score IS NOT NULL AND exam_score IS NOT NULL THEN ROUND(usual_score * 0.40 + exam_score * 0.60,2) ELSE NULL END) VIRTUAL,
  publication_status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  entered_by_user_id BIGINT UNSIGNED NOT NULL,
  published_at DATETIME(0) NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (grade_id), UNIQUE KEY uk_grade_enrollment (enrollment_id),
  CONSTRAINT fk_grade_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollment(enrollment_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_grade_user FOREIGN KEY (entered_by_user_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_grade_usual CHECK (usual_score IS NULL OR usual_score BETWEEN 0 AND 100),
  CONSTRAINT ck_grade_exam CHECK (exam_score IS NULL OR exam_score BETWEEN 0 AND 100),
  CONSTRAINT ck_grade_status CHECK (BINARY publication_status IN ('DRAFT','PUBLISHED','REVOKED')),
  CONSTRAINT ck_grade_publish CHECK ((publication_status='PUBLISHED' AND usual_score IS NOT NULL AND exam_score IS NOT NULL AND published_at IS NOT NULL) OR (publication_status<>'PUBLISHED' AND published_at IS NULL))
) ENGINE=InnoDB COMMENT='One current grade per enrollment; final_score is generated';

CREATE TABLE attendance_session (
  session_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  offering_id BIGINT UNSIGNED NOT NULL,
  session_date DATE NOT NULL,
  session_no SMALLINT UNSIGNED NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  created_by_user_id BIGINT UNSIGNED NOT NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  completed_at DATETIME(0) NULL,
  cancelled_at DATETIME(0) NULL,
  PRIMARY KEY (session_id), UNIQUE KEY uk_session_offering_date_no (offering_id,session_date,session_no),
  CONSTRAINT fk_session_offering FOREIGN KEY (offering_id) REFERENCES course_offering(offering_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_session_user FOREIGN KEY (created_by_user_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_session_no CHECK (session_no > 0),
  CONSTRAINT ck_session_status CHECK (BINARY status IN ('DRAFT','COMPLETED','CANCELLED')),
  CONSTRAINT ck_session_lifecycle CHECK ((status='DRAFT' AND completed_at IS NULL AND cancelled_at IS NULL) OR (status='COMPLETED' AND completed_at IS NOT NULL AND cancelled_at IS NULL) OR (status='CANCELLED' AND completed_at IS NULL AND cancelled_at IS NOT NULL))
) ENGINE=InnoDB COMMENT='Attendance session; roster is a fixed enrollment snapshot';

CREATE TABLE attendance_record (
  attendance_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  session_id BIGINT UNSIGNED NOT NULL,
  enrollment_id BIGINT UNSIGNED NOT NULL,
  attendance_status VARCHAR(12) NULL,
  remark VARCHAR(255) NULL,
  recorded_by_user_id BIGINT UNSIGNED NULL,
  recorded_at DATETIME(0) NULL,
  PRIMARY KEY (attendance_id), UNIQUE KEY uk_attendance_session_enrollment (session_id,enrollment_id),
  CONSTRAINT fk_attendance_session FOREIGN KEY (session_id) REFERENCES attendance_session(session_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_attendance_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollment(enrollment_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_attendance_user FOREIGN KEY (recorded_by_user_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_attendance_status CHECK (attendance_status IS NULL OR BINARY attendance_status IN ('PRESENT','LATE','ABSENT','LEAVE')),
  CONSTRAINT ck_attendance_recorded CHECK ((attendance_status IS NULL AND recorded_by_user_id IS NULL AND recorded_at IS NULL) OR (attendance_status IS NOT NULL AND recorded_by_user_id IS NOT NULL AND recorded_at IS NOT NULL))
) ENGINE=InnoDB COMMENT='Snapshot roster row; NULL means not recorded';

CREATE TABLE warning_rule (
  rule_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  rule_code VARCHAR(32) NOT NULL,
  rule_name VARCHAR(100) NOT NULL,
  warning_type VARCHAR(20) NOT NULL,
  scope_type VARCHAR(16) NOT NULL,
  course_id BIGINT UNSIGNED NULL,
  threshold_value DECIMAL(5,2) NOT NULL,
  rule_version INT UNSIGNED NOT NULL DEFAULT 1,
  severity VARCHAR(12) NOT NULL DEFAULT 'MEDIUM',
  enabled TINYINT UNSIGNED NOT NULL DEFAULT 1,
  effective_from DATETIME(0) NOT NULL,
  effective_to DATETIME(0) NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (rule_id), UNIQUE KEY uk_warning_rule_code (rule_code),
  CONSTRAINT fk_warning_rule_course FOREIGN KEY (course_id) REFERENCES course(course_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_warning_rule_type CHECK (BINARY warning_type IN ('GRADE_BELOW','ABSENCE_COUNT')),
  CONSTRAINT ck_warning_rule_scope CHECK ((scope_type='GLOBAL' AND course_id IS NULL) OR (scope_type='COURSE' AND course_id IS NOT NULL)),
  CONSTRAINT ck_warning_rule_threshold CHECK ((warning_type='GRADE_BELOW' AND threshold_value BETWEEN 0 AND 100) OR (warning_type='ABSENCE_COUNT' AND threshold_value > 0 AND threshold_value = TRUNCATE(threshold_value,0))),
  CONSTRAINT ck_warning_rule_version CHECK (rule_version > 0),
  CONSTRAINT ck_warning_rule_severity CHECK (BINARY severity IN ('LOW','MEDIUM','HIGH')),
  CONSTRAINT ck_warning_rule_enabled CHECK (enabled IN (0,1)),
  CONSTRAINT ck_warning_rule_effective CHECK (effective_to IS NULL OR effective_to > effective_from)
) ENGINE=InnoDB COMMENT='Current warning rule definition; edits increment version';

CREATE TABLE warning_record (
  warning_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  enrollment_id BIGINT UNSIGNED NOT NULL,
  rule_id BIGINT UNSIGNED NOT NULL,
  rule_version_snapshot INT UNSIGNED NOT NULL,
  threshold_snapshot DECIMAL(5,2) NOT NULL,
  actual_value DECIMAL(7,2) NOT NULL,
  reason_snapshot VARCHAR(500) NOT NULL,
  severity VARCHAR(12) NOT NULL DEFAULT 'MEDIUM',
  trigger_status VARCHAR(12) NOT NULL DEFAULT 'ACTIVE',
  handling_status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
  triggered_at DATETIME(0) NOT NULL,
  last_matched_at DATETIME(0) NOT NULL,
  resolved_at DATETIME(0) NULL,
  handled_by_user_id BIGINT UNSIGNED NULL,
  handled_at DATETIME(0) NULL,
  created_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (warning_id), UNIQUE KEY uk_warning_enrollment_rule (enrollment_id,rule_id),
  CONSTRAINT fk_warning_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollment(enrollment_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_warning_rule FOREIGN KEY (rule_id) REFERENCES warning_rule(rule_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_warning_handler FOREIGN KEY (handled_by_user_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_warning_version CHECK (rule_version_snapshot > 0),
  CONSTRAINT ck_warning_actual CHECK (actual_value >= 0),
  CONSTRAINT ck_warning_severity CHECK (BINARY severity IN ('LOW','MEDIUM','HIGH')),
  CONSTRAINT ck_warning_trigger CHECK (BINARY trigger_status IN ('ACTIVE','RESOLVED')),
  CONSTRAINT ck_warning_handling CHECK (BINARY handling_status IN ('OPEN','IN_PROGRESS','PROCESSED')),
  CONSTRAINT ck_warning_states CHECK ((trigger_status='ACTIVE' AND resolved_at IS NULL) OR (trigger_status='RESOLVED' AND resolved_at IS NOT NULL)),
  CONSTRAINT ck_warning_handled CHECK ((handling_status='OPEN' AND handled_by_user_id IS NULL AND handled_at IS NULL) OR (handling_status='IN_PROGRESS' AND handled_by_user_id IS NOT NULL AND handled_at IS NULL) OR (handling_status='PROCESSED' AND handled_by_user_id IS NOT NULL AND handled_at IS NOT NULL))
) ENGINE=InnoDB COMMENT='One current warning per enrollment and rule; stores latest snapshot';
