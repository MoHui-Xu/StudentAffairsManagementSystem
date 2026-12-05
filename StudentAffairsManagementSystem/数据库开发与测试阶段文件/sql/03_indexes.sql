-- Query-driven secondary indexes. PK/UK/FK indexes are defined in 01_database_schema.sql.
USE student_affairs_management;
CREATE INDEX ix_student_class_status_student ON student(class_id,status,student_id);
CREATE INDEX ix_offering_term_status_id ON course_offering(term_id,status,offering_id);
CREATE INDEX ix_offering_teacher_term_status_id ON course_offering(teacher_id,term_id,status,offering_id);
CREATE INDEX ix_offering_class_term_status_id ON course_offering(target_class_id,term_id,status,offering_id);
CREATE INDEX ix_enrollment_offering_status_student ON enrollment(offering_id,status,student_id);
CREATE INDEX ix_enrollment_student_status_offering ON enrollment(student_id,status,offering_id);
CREATE INDEX ix_session_offering_status_date ON attendance_session(offering_id,status,session_date,session_no);
CREATE INDEX ix_attendance_enrollment_session_status ON attendance_record(enrollment_id,session_id,attendance_status);
CREATE INDEX ix_warning_rule_status_enrollment ON warning_record(rule_id,trigger_status,enrollment_id);
