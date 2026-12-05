USE student_affairs_management;
DELIMITER $$

CREATE TRIGGER trg_sys_user_bu_role_binding BEFORE UPDATE ON sys_user FOR EACH ROW
BEGIN
  DECLARE v_code VARCHAR(20) DEFAULT NULL;
  IF NEW.role_id<>OLD.role_id THEN
    SELECT role_code INTO v_code FROM sys_role WHERE role_id=NEW.role_id;
    IF (v_code='STUDENT' AND EXISTS(SELECT 1 FROM teacher WHERE user_id=OLD.user_id)) OR
       (v_code='TEACHER' AND EXISTS(SELECT 1 FROM student WHERE user_id=OLD.user_id)) OR
       (v_code='ADMIN' AND (EXISTS(SELECT 1 FROM student WHERE user_id=OLD.user_id) OR EXISTS(SELECT 1 FROM teacher WHERE user_id=OLD.user_id))) OR
       (v_code NOT IN ('ADMIN','TEACHER','STUDENT')) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_IDENTITY_ROLE_BOUND';
    END IF;
  END IF;
END$$

CREATE TRIGGER trg_student_bi_binding BEFORE INSERT ON student FOR EACH ROW
BEGIN
  DECLARE v_code VARCHAR(20) DEFAULT NULL;
  IF NEW.user_id IS NOT NULL THEN
    SELECT role_code INTO v_code FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id WHERE u.user_id=NEW.user_id;
    IF v_code<>'STUDENT' OR EXISTS(SELECT 1 FROM teacher WHERE user_id=NEW.user_id) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_STUDENT_ACCOUNT_ROLE';
    END IF;
  END IF;
END$$

CREATE TRIGGER trg_student_bu_binding BEFORE UPDATE ON student FOR EACH ROW
BEGIN
  DECLARE v_code VARCHAR(20) DEFAULT NULL;
  IF NOT (NEW.user_id <=> OLD.user_id) AND NEW.user_id IS NOT NULL THEN
    SELECT role_code INTO v_code FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id WHERE u.user_id=NEW.user_id;
    IF v_code<>'STUDENT' OR EXISTS(SELECT 1 FROM teacher WHERE user_id=NEW.user_id) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_STUDENT_ACCOUNT_ROLE';
    END IF;
  END IF;
  IF OLD.user_id IS NOT NULL AND NOT (NEW.user_id <=> OLD.user_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_STUDENT_BINDING_IMMUTABLE';
  END IF;
END$$

CREATE TRIGGER trg_teacher_bi_binding BEFORE INSERT ON teacher FOR EACH ROW
BEGIN
  DECLARE v_code VARCHAR(20) DEFAULT NULL;
  IF NEW.user_id IS NOT NULL THEN
    SELECT role_code INTO v_code FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id WHERE u.user_id=NEW.user_id;
    IF v_code<>'TEACHER' OR EXISTS(SELECT 1 FROM student WHERE user_id=NEW.user_id) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_TEACHER_ACCOUNT_ROLE';
    END IF;
  END IF;
END$$

CREATE TRIGGER trg_teacher_bu_binding BEFORE UPDATE ON teacher FOR EACH ROW
BEGIN
  DECLARE v_code VARCHAR(20) DEFAULT NULL;
  IF NOT (NEW.user_id <=> OLD.user_id) AND NEW.user_id IS NOT NULL THEN
    SELECT role_code INTO v_code FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id WHERE u.user_id=NEW.user_id;
    IF v_code<>'TEACHER' OR EXISTS(SELECT 1 FROM student WHERE user_id=NEW.user_id) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_TEACHER_ACCOUNT_ROLE';
    END IF;
  END IF;
  IF OLD.user_id IS NOT NULL AND NOT (NEW.user_id <=> OLD.user_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_TEACHER_BINDING_IMMUTABLE';
  END IF;
END$$

CREATE TRIGGER trg_offering_bu_guard BEFORE UPDATE ON course_offering FOR EACH ROW
BEGIN
  DECLARE v_count INT DEFAULT 0;
  IF (NEW.course_id<>OLD.course_id OR NEW.term_id<>OLD.term_id OR NEW.teacher_id<>OLD.teacher_id OR
      NOT (NEW.target_class_id <=> OLD.target_class_id) OR NEW.offering_code<>OLD.offering_code OR
      NEW.enroll_open_at<>OLD.enroll_open_at OR NEW.enroll_close_at<>OLD.enroll_close_at OR NEW.drop_deadline<>OLD.drop_deadline)
     AND (EXISTS(SELECT 1 FROM enrollment WHERE offering_id=OLD.offering_id) OR EXISTS(SELECT 1 FROM attendance_session WHERE offering_id=OLD.offering_id)) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_OFFERING_HISTORY_IMMUTABLE';
  END IF;
  IF NEW.capacity<OLD.capacity THEN
    SELECT COUNT(*) INTO v_count FROM enrollment WHERE offering_id=OLD.offering_id AND status='ACTIVE';
    IF NEW.capacity<v_count THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_CAPACITY_BELOW_ENROLLED'; END IF;
  END IF;
  IF NEW.status<>OLD.status THEN
    IF NOT ((OLD.status='DRAFT' AND NEW.status IN ('OPEN','CANCELLED')) OR
            (OLD.status='OPEN' AND NEW.status IN ('CLOSED','CANCELLED')) OR
            (OLD.status='CLOSED' AND NEW.status='CANCELLED')) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_OFFERING_STATUS_TRANSITION';
    END IF;
    IF NEW.status='CANCELLED' THEN
      IF OLD.status='DRAFT' AND (EXISTS(SELECT 1 FROM enrollment WHERE offering_id=OLD.offering_id) OR EXISTS(SELECT 1 FROM attendance_session WHERE offering_id=OLD.offering_id)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_CANCEL_DRAFT_HAS_HISTORY';
      END IF;
      IF EXISTS(SELECT 1 FROM grade_record gr JOIN enrollment e ON e.enrollment_id=gr.enrollment_id WHERE e.offering_id=OLD.offering_id) OR
         EXISTS(SELECT 1 FROM attendance_session WHERE offering_id=OLD.offering_id AND status='COMPLETED') OR
         EXISTS(SELECT 1 FROM attendance_session WHERE offering_id=OLD.offering_id AND status='DRAFT') OR
         EXISTS(SELECT 1 FROM enrollment WHERE offering_id=OLD.offering_id AND status='ACTIVE') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_CANCEL_OFFERING_ORDER_OR_HISTORY';
      END IF;
    END IF;
  END IF;
END$$

CREATE TRIGGER trg_enrollment_bu_guard BEFORE UPDATE ON enrollment FOR EACH ROW
BEGIN
  DECLARE v_registered INT DEFAULT 0;
  IF NEW.student_id<>OLD.student_id OR NEW.offering_id<>OLD.offering_id THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ENROLLMENT_IDENTITY_IMMUTABLE';
  END IF;
  IF NEW.status<>OLD.status AND NOT ((OLD.status='ACTIVE' AND NEW.status='DROPPED') OR (OLD.status='DROPPED' AND NEW.status='ACTIVE')) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ENROLLMENT_STATUS_TRANSITION';
  END IF;
  IF OLD.status='ACTIVE' AND NEW.status='DROPPED' THEN
    IF EXISTS(SELECT 1 FROM grade_record WHERE enrollment_id=OLD.enrollment_id) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_DROP_HAS_GRADE';
    END IF;
    SELECT COUNT(*) INTO v_registered FROM attendance_record ar JOIN attendance_session s ON s.session_id=ar.session_id
     WHERE ar.enrollment_id=OLD.enrollment_id AND s.status='DRAFT' AND ar.attendance_status IS NOT NULL;
    IF v_registered>0 OR EXISTS(SELECT 1 FROM attendance_record ar JOIN attendance_session s ON s.session_id=ar.session_id WHERE ar.enrollment_id=OLD.enrollment_id AND s.status='COMPLETED') THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_DROP_HAS_ATTENDANCE';
    END IF;
  END IF;
END$$

CREATE TRIGGER trg_grade_bi_guard BEFORE INSERT ON grade_record FOR EACH ROW
BEGIN
  DECLARE v_status VARCHAR(16) DEFAULT NULL;
  SELECT status INTO v_status FROM enrollment WHERE enrollment_id=NEW.enrollment_id;
  IF v_status<>'ACTIVE' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_GRADE_ENROLLMENT_NOT_ACTIVE'; END IF;
END$$

CREATE TRIGGER trg_grade_bu_guard BEFORE UPDATE ON grade_record FOR EACH ROW
BEGIN
  DECLARE v_status VARCHAR(16) DEFAULT NULL;
  IF NEW.enrollment_id<>OLD.enrollment_id THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_GRADE_ENROLLMENT_IMMUTABLE'; END IF;
  SELECT status INTO v_status FROM enrollment WHERE enrollment_id=NEW.enrollment_id;
  IF v_status<>'ACTIVE' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_GRADE_ENROLLMENT_NOT_ACTIVE'; END IF;
  IF OLD.publication_status='PUBLISHED' AND (NOT (NEW.usual_score <=> OLD.usual_score) OR NOT (NEW.exam_score <=> OLD.exam_score)) THEN
    SET NEW.publication_status='DRAFT'; SET NEW.published_at=NULL;
  END IF;
END$$

CREATE TRIGGER trg_session_bi_guard BEFORE INSERT ON attendance_session FOR EACH ROW
BEGIN
  DECLARE v_count INT DEFAULT 0;
  DECLARE v_start DATE DEFAULT NULL;
  DECLARE v_end DATE DEFAULT NULL;
  DECLARE v_offering_status VARCHAR(16) DEFAULT NULL;
  SELECT t.start_date,t.end_date,o.status INTO v_start,v_end,v_offering_status
    FROM course_offering o JOIN academic_term t ON t.term_id=o.term_id WHERE o.offering_id=NEW.offering_id;
  IF v_offering_status IS NULL OR v_offering_status='CANCELLED' OR NEW.session_date<v_start OR NEW.session_date>v_end THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_SESSION_OFFERING_OR_DATE';
  END IF;
  SELECT COUNT(*) INTO v_count FROM enrollment WHERE offering_id=NEW.offering_id AND status='ACTIVE';
  IF v_count=0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_SESSION_EMPTY_ROSTER'; END IF;
END$$

CREATE TRIGGER trg_session_bu_guard BEFORE UPDATE ON attendance_session FOR EACH ROW
BEGIN
  DECLARE v_count INT DEFAULT 0;
  IF NEW.offering_id<>OLD.offering_id OR NEW.session_date<>OLD.session_date OR NEW.session_no<>OLD.session_no THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_SESSION_IDENTITY_IMMUTABLE';
  END IF;
  IF OLD.status<>'DRAFT' AND NEW.status<>OLD.status THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_SESSION_TERMINAL'; END IF;
  IF OLD.status='DRAFT' AND NEW.status='COMPLETED' THEN
    SELECT COUNT(*) INTO v_count FROM attendance_record WHERE session_id=OLD.session_id;
    IF v_count=0 OR EXISTS(SELECT 1 FROM attendance_record WHERE session_id=OLD.session_id AND attendance_status IS NULL) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_SESSION_ROSTER_INCOMPLETE';
    END IF;
  END IF;
  IF OLD.status='DRAFT' AND NEW.status='CANCELLED' THEN
    SET NEW.completed_at=NULL;
    SET NEW.cancelled_at=COALESCE(NEW.cancelled_at,CURRENT_TIMESTAMP);
  END IF;
END$$

CREATE TRIGGER trg_attendance_bi_guard BEFORE INSERT ON attendance_record FOR EACH ROW
BEGIN
  DECLARE v_session_status VARCHAR(16) DEFAULT NULL;
  DECLARE v_session_offering BIGINT UNSIGNED DEFAULT NULL;
  DECLARE v_enrollment_status VARCHAR(16) DEFAULT NULL;
  DECLARE v_enrollment_offering BIGINT UNSIGNED DEFAULT NULL;
  SELECT status,offering_id INTO v_session_status,v_session_offering FROM attendance_session WHERE session_id=NEW.session_id;
  SELECT status,offering_id INTO v_enrollment_status,v_enrollment_offering FROM enrollment WHERE enrollment_id=NEW.enrollment_id;
  IF v_session_status<>'DRAFT' OR v_enrollment_status<>'ACTIVE' OR v_session_offering<>v_enrollment_offering OR NEW.attendance_status IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ATTENDANCE_ROSTER_INVALID';
  END IF;
  IF NEW.recorded_by_user_id IS NOT NULL OR NEW.recorded_at IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ATTENDANCE_SNAPSHOT_MUST_BE_EMPTY';
  END IF;
END$$

CREATE TRIGGER trg_attendance_bu_guard BEFORE UPDATE ON attendance_record FOR EACH ROW
BEGIN
  DECLARE v_status VARCHAR(16) DEFAULT NULL;
  IF NEW.session_id<>OLD.session_id OR NEW.enrollment_id<>OLD.enrollment_id THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ATTENDANCE_MEMBERSHIP_IMMUTABLE';
  END IF;
  SELECT status INTO v_status FROM attendance_session WHERE session_id=OLD.session_id;
  IF v_status='CANCELLED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ATTENDANCE_CANCELLED_IMMUTABLE'; END IF;
  IF v_status='DRAFT' THEN
    IF NOT (NEW.attendance_status <=> OLD.attendance_status) THEN
      IF NEW.attendance_status IS NULL THEN
        SET NEW.recorded_by_user_id=NULL; SET NEW.recorded_at=NULL;
      ELSE
        SET NEW.recorded_by_user_id=COALESCE(NEW.recorded_by_user_id,OLD.recorded_by_user_id);
        SET NEW.recorded_at=COALESCE(NEW.recorded_at,CURRENT_TIMESTAMP);
      END IF;
    END IF;
  ELSEIF v_status='COMPLETED' THEN
    -- The service must authenticate and audit a controlled admin correction.
    IF NOT (NEW.attendance_status <=> OLD.attendance_status) OR NOT (NEW.remark <=> OLD.remark) THEN
      SET NEW.recorded_by_user_id=COALESCE(NEW.recorded_by_user_id,OLD.recorded_by_user_id);
      SET NEW.recorded_at=COALESCE(NEW.recorded_at,CURRENT_TIMESTAMP);
    ELSEIF NEW.recorded_by_user_id<>OLD.recorded_by_user_id OR NEW.recorded_at<>OLD.recorded_at THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ATTENDANCE_AUDIT_FIELDS_IMMUTABLE';
    END IF;
  ELSE
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ATTENDANCE_CANCELLED_IMMUTABLE';
  END IF;
END$$

CREATE TRIGGER trg_attendance_bd_guard BEFORE DELETE ON attendance_record FOR EACH ROW
BEGIN
  DECLARE v_status VARCHAR(16) DEFAULT NULL;
  SELECT status INTO v_status FROM attendance_session WHERE session_id=OLD.session_id;
  IF v_status<>'DRAFT' OR OLD.attendance_status IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_ATTENDANCE_DELETE_HISTORY';
  END IF;
END$$

CREATE TRIGGER trg_warning_rule_bu_version BEFORE UPDATE ON warning_rule FOR EACH ROW
BEGIN
  IF NEW.warning_type<>OLD.warning_type OR NEW.scope_type<>OLD.scope_type OR NOT (NEW.course_id <=> OLD.course_id) OR NEW.rule_code<>OLD.rule_code THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_WARNING_RULE_SCOPE_IMMUTABLE';
  END IF;
  IF (NEW.rule_name<>OLD.rule_name OR NEW.threshold_value<>OLD.threshold_value OR NEW.severity<>OLD.severity OR NEW.enabled<>OLD.enabled OR NEW.effective_from<>OLD.effective_from OR NOT (NEW.effective_to <=> OLD.effective_to)) AND NEW.rule_version<=OLD.rule_version THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_WARNING_RULE_VERSION_REQUIRED';
  END IF;
END$$

CREATE TRIGGER trg_warning_bi_guard BEFORE INSERT ON warning_record FOR EACH ROW
BEGIN
  DECLARE v_version INT UNSIGNED DEFAULT NULL;
  DECLARE v_threshold DECIMAL(5,2) DEFAULT NULL;
  DECLARE v_severity VARCHAR(12) DEFAULT NULL;
  DECLARE v_course BIGINT UNSIGNED DEFAULT NULL;
  DECLARE v_scope VARCHAR(16) DEFAULT NULL;
  SELECT rule_version,threshold_value,severity,course_id,scope_type INTO v_version,v_threshold,v_severity,v_course,v_scope FROM warning_rule WHERE rule_id=NEW.rule_id;
  IF NEW.rule_version_snapshot<>v_version OR NEW.threshold_snapshot<>v_threshold OR NEW.severity<>v_severity OR
     (v_scope='COURSE' AND NOT EXISTS(SELECT 1 FROM enrollment e JOIN course_offering o ON o.offering_id=e.offering_id WHERE e.enrollment_id=NEW.enrollment_id AND o.course_id=v_course)) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_WARNING_SNAPSHOT_SCOPE';
  END IF;
END$$

CREATE TRIGGER trg_warning_bu_guard BEFORE UPDATE ON warning_record FOR EACH ROW
BEGIN
  DECLARE v_version INT UNSIGNED DEFAULT NULL;
  DECLARE v_threshold DECIMAL(5,2) DEFAULT NULL;
  DECLARE v_severity VARCHAR(12) DEFAULT NULL;
  DECLARE v_course BIGINT UNSIGNED DEFAULT NULL;
  DECLARE v_scope VARCHAR(16) DEFAULT NULL;
  IF NEW.enrollment_id<>OLD.enrollment_id OR NEW.rule_id<>OLD.rule_id THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_WARNING_IDENTITY_IMMUTABLE'; END IF;
  IF NEW.rule_version_snapshot<>OLD.rule_version_snapshot OR NEW.threshold_snapshot<>OLD.threshold_snapshot OR NEW.severity<>OLD.severity THEN
    SELECT rule_version,threshold_value,severity,course_id,scope_type INTO v_version,v_threshold,v_severity,v_course,v_scope FROM warning_rule WHERE rule_id=NEW.rule_id;
    IF NEW.rule_version_snapshot<>v_version OR NEW.threshold_snapshot<>v_threshold OR NEW.severity<>v_severity OR
       (v_scope='COURSE' AND NOT EXISTS(SELECT 1 FROM enrollment e JOIN course_offering o ON o.offering_id=e.offering_id WHERE e.enrollment_id=NEW.enrollment_id AND o.course_id=v_course)) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_WARNING_SNAPSHOT_SCOPE';
    END IF;
  END IF;
END$$

DELIMITER ;
