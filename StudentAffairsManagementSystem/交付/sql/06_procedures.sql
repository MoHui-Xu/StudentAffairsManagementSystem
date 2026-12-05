USE student_affairs_management;
DELIMITER $$

CREATE PROCEDURE sp_refresh_academic_warnings(IN p_term_id BIGINT UNSIGNED)
main: BEGIN
  DECLARE v_lock INT DEFAULT 0;
  DECLARE v_in_txn TINYINT DEFAULT 0;
  DECLARE v_now DATETIME(0);
  DECLARE v_exists INT DEFAULT 1;
  DECLARE v_hit_total INT DEFAULT 0;
  DECLARE v_inserted INT DEFAULT 0;
  DECLARE v_updated INT DEFAULT 0;
  DECLARE v_reactivated INT DEFAULT 0;
  DECLARE v_resolved INT DEFAULT 0;
  DECLARE v_unchanged INT DEFAULT 0;
  DECLARE v_started_at DATETIME(0);
  DECLARE v_completed_at DATETIME(0);

  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    IF v_in_txn=1 THEN ROLLBACK; END IF;
    DROP TEMPORARY TABLE IF EXISTS tmp_warning_hits;
    IF v_lock=1 THEN DO RELEASE_LOCK('sams_academic_warning_refresh'); END IF;
    RESIGNAL;
  END;

  IF p_term_id IS NOT NULL THEN
    SELECT COUNT(*) INTO v_exists FROM academic_term WHERE term_id=p_term_id;
    IF v_exists=0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_WARNING_TERM_NOT_FOUND'; END IF;
  END IF;

  SELECT GET_LOCK('sams_academic_warning_refresh',30) INTO v_lock;
  IF v_lock IS NULL OR v_lock<>1 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E_WARNING_REFRESH_LOCK_TIMEOUT'; END IF;

  SET TRANSACTION ISOLATION LEVEL REPEATABLE READ;
  START TRANSACTION WITH CONSISTENT SNAPSHOT;
  SET v_in_txn=1;
  SET v_now=CURRENT_TIMESTAMP;
  SET v_started_at=v_now;

  CREATE TEMPORARY TABLE tmp_warning_hits (
    enrollment_id BIGINT UNSIGNED NOT NULL,
    rule_id BIGINT UNSIGNED NOT NULL,
    rule_version_snapshot INT UNSIGNED NOT NULL,
    threshold_snapshot DECIMAL(5,2) NOT NULL,
    actual_value DECIMAL(7,2) NOT NULL,
    reason_snapshot VARCHAR(500) NOT NULL,
    severity VARCHAR(12) NOT NULL,
    PRIMARY KEY(enrollment_id,rule_id)
  ) ENGINE=InnoDB;

  -- Grade alert: published, complete scores only; strict less-than threshold.
  INSERT INTO tmp_warning_hits
  SELECT e.enrollment_id,r.rule_id,r.rule_version,r.threshold_value,gr.final_score,
         CONCAT('Final score ',FORMAT(gr.final_score,2),' is below ',FORMAT(r.threshold_value,2)),r.severity
  FROM enrollment e JOIN course_offering o ON o.offering_id=e.offering_id
  JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
  JOIN warning_rule r ON r.warning_type='GRADE_BELOW' AND r.enabled=1
       AND r.effective_from<=v_now AND (r.effective_to IS NULL OR r.effective_to>v_now)
       AND (r.scope_type='GLOBAL' OR (r.scope_type='COURSE' AND r.course_id=o.course_id))
  WHERE e.status='ACTIVE' AND gr.publication_status='PUBLISHED'
    AND gr.final_score IS NOT NULL AND gr.final_score<r.threshold_value
    AND (p_term_id IS NULL OR o.term_id=p_term_id);

  -- Absence alert: completed sessions only. Draft/cancelled, late, leave and NULL do not count.
  INSERT INTO tmp_warning_hits
  SELECT e.enrollment_id,r.rule_id,r.rule_version,r.threshold_value,CAST(COUNT(*) AS DECIMAL(7,2)),
         CONCAT('Completed-session absences ',COUNT(*),' meet threshold ',r.threshold_value),r.severity
  FROM enrollment e JOIN course_offering o ON o.offering_id=e.offering_id
  JOIN attendance_record ar ON ar.enrollment_id=e.enrollment_id AND ar.attendance_status='ABSENT'
  JOIN attendance_session s ON s.session_id=ar.session_id AND s.offering_id=o.offering_id AND s.status='COMPLETED'
  JOIN warning_rule r ON r.warning_type='ABSENCE_COUNT' AND r.enabled=1
       AND r.effective_from<=v_now AND (r.effective_to IS NULL OR r.effective_to>v_now)
       AND (r.scope_type='GLOBAL' OR (r.scope_type='COURSE' AND r.course_id=o.course_id))
  WHERE e.status='ACTIVE' AND (p_term_id IS NULL OR o.term_id=p_term_id)
  GROUP BY e.enrollment_id,r.rule_id,r.rule_version,r.threshold_value,r.severity
  HAVING COUNT(*)>=r.threshold_value;

  SELECT COUNT(*) INTO v_hit_total FROM tmp_warning_hits;
  SELECT COUNT(*) INTO v_inserted FROM tmp_warning_hits h LEFT JOIN warning_record w
    ON w.enrollment_id=h.enrollment_id AND w.rule_id=h.rule_id WHERE w.warning_id IS NULL;
  SELECT COUNT(*) INTO v_reactivated FROM tmp_warning_hits h JOIN warning_record w
    ON w.enrollment_id=h.enrollment_id AND w.rule_id=h.rule_id WHERE w.trigger_status='RESOLVED';
  SELECT COUNT(*) INTO v_updated FROM tmp_warning_hits h JOIN warning_record w
    ON w.enrollment_id=h.enrollment_id AND w.rule_id=h.rule_id WHERE w.trigger_status='ACTIVE'
     AND (w.rule_version_snapshot<>h.rule_version_snapshot OR w.threshold_snapshot<>h.threshold_snapshot
       OR w.actual_value<>h.actual_value OR w.reason_snapshot<>h.reason_snapshot OR w.severity<>h.severity);
  SELECT COUNT(*) INTO v_unchanged FROM tmp_warning_hits h JOIN warning_record w
    ON w.enrollment_id=h.enrollment_id AND w.rule_id=h.rule_id WHERE w.trigger_status='ACTIVE'
     AND w.rule_version_snapshot=h.rule_version_snapshot AND w.threshold_snapshot=h.threshold_snapshot
     AND w.actual_value=h.actual_value AND w.reason_snapshot=h.reason_snapshot AND w.severity=h.severity;
  SELECT COUNT(*) INTO v_resolved FROM warning_record w JOIN enrollment e ON e.enrollment_id=w.enrollment_id
       JOIN course_offering o ON o.offering_id=e.offering_id
    WHERE w.trigger_status='ACTIVE' AND (p_term_id IS NULL OR o.term_id=p_term_id)
      AND NOT EXISTS(SELECT 1 FROM tmp_warning_hits h WHERE h.enrollment_id=w.enrollment_id AND h.rule_id=w.rule_id);

  INSERT INTO warning_record(enrollment_id,rule_id,rule_version_snapshot,threshold_snapshot,actual_value,reason_snapshot,
      severity,trigger_status,handling_status,triggered_at,last_matched_at,resolved_at,handled_by_user_id,handled_at,created_at,updated_at)
  SELECT h.enrollment_id,h.rule_id,h.rule_version_snapshot,h.threshold_snapshot,h.actual_value,h.reason_snapshot,
      h.severity,'ACTIVE','OPEN',v_now,v_now,NULL,NULL,NULL,v_now,v_now
  FROM tmp_warning_hits h LEFT JOIN warning_record w ON w.enrollment_id=h.enrollment_id AND w.rule_id=h.rule_id
  WHERE w.warning_id IS NULL;

  -- Active matches retain staff handling state; only latest facts/timestamp change.
  UPDATE warning_record w JOIN tmp_warning_hits h ON h.enrollment_id=w.enrollment_id AND h.rule_id=w.rule_id
    SET w.rule_version_snapshot=h.rule_version_snapshot,w.threshold_snapshot=h.threshold_snapshot,
        w.actual_value=h.actual_value,w.reason_snapshot=h.reason_snapshot,w.severity=h.severity,
        w.last_matched_at=v_now,w.updated_at=v_now
    WHERE w.trigger_status='ACTIVE';

  -- Resolved hits reopen the same current row and clear old handling lifecycle.
  UPDATE warning_record w JOIN tmp_warning_hits h ON h.enrollment_id=w.enrollment_id AND h.rule_id=w.rule_id
    SET w.rule_version_snapshot=h.rule_version_snapshot,w.threshold_snapshot=h.threshold_snapshot,
        w.actual_value=h.actual_value,w.reason_snapshot=h.reason_snapshot,w.severity=h.severity,
        w.trigger_status='ACTIVE',w.handling_status='OPEN',w.triggered_at=v_now,w.last_matched_at=v_now,
        w.resolved_at=NULL,w.handled_by_user_id=NULL,w.handled_at=NULL,w.updated_at=v_now
    WHERE w.trigger_status='RESOLVED';

  UPDATE warning_record w JOIN enrollment e ON e.enrollment_id=w.enrollment_id
    JOIN course_offering o ON o.offering_id=e.offering_id
    SET w.trigger_status='RESOLVED',w.resolved_at=v_now,w.updated_at=v_now
    WHERE w.trigger_status='ACTIVE' AND (p_term_id IS NULL OR o.term_id=p_term_id)
      AND NOT EXISTS(SELECT 1 FROM tmp_warning_hits h WHERE h.enrollment_id=w.enrollment_id AND h.rule_id=w.rule_id);

  DROP TEMPORARY TABLE tmp_warning_hits;
  COMMIT;
  SET v_in_txn=0;
  SET v_completed_at=CURRENT_TIMESTAMP;
  DO RELEASE_LOCK('sams_academic_warning_refresh');
  SET v_lock=0;
  SELECT p_term_id AS scope_term_id,v_started_at AS started_at,v_completed_at AS completed_at,
         v_now AS evaluation_time,v_hit_total AS hit_total,
         v_inserted AS inserted_count,v_updated AS updated_count,v_reactivated AS reactivated_count,
         v_resolved AS resolved_count,v_unchanged AS unchanged_count;
END$$

DELIMITER ;
