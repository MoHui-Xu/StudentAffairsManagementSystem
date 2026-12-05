package org.example.studentaffairsmanagementsystem.attendance.repository;

import org.example.studentaffairsmanagementsystem.attendance.entity.AttendanceModels;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AttendanceRepository {
    private final JdbcTemplate jdbc;

    public AttendanceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AttendanceModels.SessionLock> findSessionContext(long sessionId) {
        List<AttendanceModels.SessionLock> rows = jdbc.query("""
                SELECT s.session_id,s.offering_id,o.teacher_id,s.session_date,s.session_no,s.status,
                       t.start_date AS term_start_date,t.end_date AS term_end_date,
                       o.status AS offering_status
                  FROM attendance_session s
                  JOIN course_offering o ON o.offering_id=s.offering_id
                  JOIN academic_term t ON t.term_id=o.term_id
                 WHERE s.session_id=?
                """, (rs, i) -> new AttendanceModels.SessionLock(
                rs.getLong("session_id"),
                rs.getLong("offering_id"),
                rs.getLong("teacher_id"),
                rs.getDate("session_date").toLocalDate(),
                rs.getInt("session_no"),
                rs.getString("status"),
                rs.getDate("term_start_date").toLocalDate(),
                rs.getDate("term_end_date").toLocalDate(),
                rs.getString("offering_status")
        ), sessionId);
        return rows.stream().findFirst();
    }

    public Optional<AttendanceModels.SessionLock> lockSession(long sessionId) {
        List<AttendanceModels.SessionLock> rows = jdbc.query("""
                SELECT s.session_id,s.offering_id,o.teacher_id,s.session_date,s.session_no,s.status,
                       t.start_date AS term_start_date,t.end_date AS term_end_date,
                       o.status AS offering_status
                  FROM attendance_session s
                  JOIN course_offering o ON o.offering_id=s.offering_id
                  JOIN academic_term t ON t.term_id=o.term_id
                 WHERE s.session_id=? FOR UPDATE
                """, (rs, i) -> new AttendanceModels.SessionLock(
                rs.getLong("session_id"),
                rs.getLong("offering_id"),
                rs.getLong("teacher_id"),
                rs.getDate("session_date").toLocalDate(),
                rs.getInt("session_no"),
                rs.getString("status"),
                rs.getDate("term_start_date").toLocalDate(),
                rs.getDate("term_end_date").toLocalDate(),
                rs.getString("offering_status")
        ), sessionId);
        return rows.stream().findFirst();
    }

    public List<Long> lockActiveEnrollmentIds(long offeringId) {
        return jdbc.queryForList("""
                SELECT enrollment_id FROM enrollment
                 WHERE offering_id=? AND status='ACTIVE'
                 ORDER BY enrollment_id FOR UPDATE
                """, Long.class, offeringId);
    }

    public long insertSession(
            long offeringId, LocalDate date, int sessionNo, long createdBy
    ) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO attendance_session(
                        offering_id,session_date,session_no,status,created_by_user_id,created_at
                    ) VALUES(?,?,?,'DRAFT',?,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, offeringId);
            statement.setDate(2, Date.valueOf(date));
            statement.setInt(3, sessionNo);
            statement.setLong(4, createdBy);
            return statement;
        }, holder);
        Number key = holder.getKey();
        if (key == null) {
            throw new IllegalStateException("Session insert did not return an id");
        }
        return key.longValue();
    }

    public void insertSnapshot(long sessionId, long enrollmentId) {
        jdbc.update("""
                INSERT INTO attendance_record(
                    session_id,enrollment_id,attendance_status,remark,
                    recorded_by_user_id,recorded_at
                ) VALUES(?,?,NULL,NULL,NULL,NULL)
                """, sessionId, enrollmentId);
    }

    public List<AttendanceModels.SessionSummary> findSessionsByOffering(long offeringId) {
        return jdbc.query("""
                SELECT s.session_id,s.offering_id,o.offering_code,c.course_code,c.course_name,
                       s.session_date,s.session_no,s.status,
                       COUNT(ar.attendance_id) AS expected_count,
                       SUM(CASE WHEN ar.attendance_status IS NOT NULL THEN 1 ELSE 0 END) AS registered_count,
                       s.created_at,s.completed_at,s.cancelled_at
                  FROM attendance_session s
                  JOIN course_offering o ON o.offering_id=s.offering_id
                  JOIN course c ON c.course_id=o.course_id
                  LEFT JOIN attendance_record ar ON ar.session_id=s.session_id
                 WHERE s.offering_id=?
                 GROUP BY s.session_id,o.offering_code,c.course_code,c.course_name
                 ORDER BY s.session_date,s.session_no,s.session_id
                """, (rs, i) -> new AttendanceModels.SessionSummary(
                rs.getLong("session_id"),
                rs.getLong("offering_id"),
                rs.getString("offering_code"),
                rs.getString("course_code"),
                rs.getString("course_name"),
                rs.getDate("session_date").toLocalDate(),
                rs.getInt("session_no"),
                rs.getString("status"),
                rs.getLong("expected_count"),
                rs.getLong("registered_count"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getObject("completed_at", LocalDateTime.class),
                rs.getObject("cancelled_at", LocalDateTime.class)
        ), offeringId);
    }

    public List<AttendanceModels.AttendanceRow> findRecords(long sessionId) {
        return jdbc.query("""
                SELECT ar.attendance_id,ar.session_id,ar.enrollment_id,e.student_id,
                       s.student_no,s.student_name,ar.attendance_status,ar.remark,
                       ar.recorded_by_user_id,ar.recorded_at
                  FROM attendance_record ar
                  JOIN enrollment e ON e.enrollment_id=ar.enrollment_id
                  JOIN student s ON s.student_id=e.student_id
                 WHERE ar.session_id=?
                 ORDER BY s.student_no
                """, (rs, i) -> new AttendanceModels.AttendanceRow(
                rs.getLong("attendance_id"),
                rs.getLong("session_id"),
                rs.getLong("enrollment_id"),
                rs.getLong("student_id"),
                rs.getString("student_no"),
                rs.getString("student_name"),
                rs.getString("attendance_status"),
                rs.getString("remark"),
                nullableLong(rs.getObject("recorded_by_user_id")),
                rs.getObject("recorded_at", LocalDateTime.class)
        ), sessionId);
    }

    public List<Long> validEnrollmentIds(long sessionId, List<Long> enrollmentIds) {
        if (enrollmentIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", enrollmentIds.stream().map(ignored -> "?").toList());
        Object[] args = new Object[enrollmentIds.size() + 1];
        args[0] = sessionId;
        for (int i = 0; i < enrollmentIds.size(); i++) {
            args[i + 1] = enrollmentIds.get(i);
        }
        return jdbc.queryForList("""
                SELECT ar.enrollment_id
                  FROM attendance_record ar
                  JOIN attendance_session s ON s.session_id=ar.session_id
                  JOIN enrollment e ON e.enrollment_id=ar.enrollment_id
                 WHERE ar.session_id=? AND ar.enrollment_id IN (%s)
                   AND e.status='ACTIVE' AND e.offering_id=s.offering_id
                 ORDER BY ar.enrollment_id FOR UPDATE
                """.formatted(placeholders), Long.class, args);
    }

    public List<Long> lockEnrollmentIds(long offeringId, List<Long> enrollmentIds) {
        if (enrollmentIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", enrollmentIds.stream().map(ignored -> "?").toList());
        Object[] args = new Object[enrollmentIds.size() + 1];
        args[0] = offeringId;
        for (int i = 0; i < enrollmentIds.size(); i++) {
            args[i + 1] = enrollmentIds.get(i);
        }
        return jdbc.queryForList("""
                SELECT enrollment_id FROM enrollment
                 WHERE offering_id=? AND status='ACTIVE' AND enrollment_id IN (%s)
                 ORDER BY enrollment_id FOR UPDATE
                """.formatted(placeholders), Long.class, args);
    }

    public int updateRecord(
            long sessionId, long enrollmentId, String status, String remark, long userId
    ) {
        return jdbc.update("""
                UPDATE attendance_record
                   SET attendance_status=?,remark=?,recorded_by_user_id=?,recorded_at=CURRENT_TIMESTAMP
                 WHERE session_id=? AND enrollment_id=?
                """, status, remark, userId, sessionId, enrollmentId);
    }

    public long unregisteredCount(long sessionId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM attendance_record
                 WHERE session_id=? AND attendance_status IS NULL
                """, Long.class, sessionId);
        return count == null ? 0 : count;
    }

    public long recordCount(long sessionId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM attendance_record WHERE session_id=?
                """, Long.class, sessionId);
        return count == null ? 0 : count;
    }

    public int complete(long sessionId) {
        return jdbc.update("""
                UPDATE attendance_session
                   SET status='COMPLETED',completed_at=CURRENT_TIMESTAMP,cancelled_at=NULL
                 WHERE session_id=? AND status='DRAFT'
                """, sessionId);
    }

    public int cancel(long sessionId) {
        return jdbc.update("""
                UPDATE attendance_session
                   SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,completed_at=NULL
                 WHERE session_id=? AND status='DRAFT'
                """, sessionId);
    }

    public Optional<AttendanceModels.RecordLock> lockRecord(long attendanceId) {
        List<AttendanceModels.RecordLock> rows = jdbc.query("""
                SELECT ar.attendance_id,ar.session_id,ar.enrollment_id,s.offering_id,o.teacher_id,
                       s.status AS session_status,ar.attendance_status
                  FROM attendance_record ar
                  JOIN attendance_session s ON s.session_id=ar.session_id
                  JOIN course_offering o ON o.offering_id=s.offering_id
                 WHERE ar.attendance_id=? FOR UPDATE
                """, (rs, i) -> new AttendanceModels.RecordLock(
                rs.getLong("attendance_id"),
                rs.getLong("session_id"),
                rs.getLong("enrollment_id"),
                rs.getLong("offering_id"),
                rs.getLong("teacher_id"),
                rs.getString("session_status"),
                rs.getString("attendance_status")
        ), attendanceId);
        return rows.stream().findFirst();
    }

    public Optional<AttendanceModels.RecordLock> findRecordContext(long attendanceId) {
        List<AttendanceModels.RecordLock> rows = jdbc.query("""
                SELECT ar.attendance_id,ar.session_id,ar.enrollment_id,s.offering_id,o.teacher_id,
                       s.status AS session_status,ar.attendance_status
                  FROM attendance_record ar
                  JOIN attendance_session s ON s.session_id=ar.session_id
                  JOIN course_offering o ON o.offering_id=s.offering_id
                 WHERE ar.attendance_id=?
                """, (rs, i) -> new AttendanceModels.RecordLock(
                rs.getLong("attendance_id"),
                rs.getLong("session_id"),
                rs.getLong("enrollment_id"),
                rs.getLong("offering_id"),
                rs.getLong("teacher_id"),
                rs.getString("session_status"),
                rs.getString("attendance_status")
        ), attendanceId);
        return rows.stream().findFirst();
    }

    public int correctRecord(long attendanceId, String status, String remark, long userId) {
        return jdbc.update("""
                UPDATE attendance_record
                   SET attendance_status=?,remark=?,recorded_by_user_id=?,recorded_at=CURRENT_TIMESTAMP
                 WHERE attendance_id=?
                """, status, remark, userId, attendanceId);
    }

    public List<AttendanceModels.AttendanceRow> findForStudent(long studentId) {
        return jdbc.query("""
                SELECT ar.attendance_id,ar.session_id,ar.enrollment_id,e.student_id,
                       s.student_no,s.student_name,ar.attendance_status,ar.remark,
                       ar.recorded_by_user_id,ar.recorded_at
                  FROM attendance_record ar
                  JOIN enrollment e ON e.enrollment_id=ar.enrollment_id
                  JOIN student s ON s.student_id=e.student_id
                  JOIN attendance_session ss ON ss.session_id=ar.session_id
                 WHERE e.student_id=?
                 ORDER BY ss.session_date DESC,ss.session_no DESC
                """, (rs, i) -> new AttendanceModels.AttendanceRow(
                rs.getLong("attendance_id"),
                rs.getLong("session_id"),
                rs.getLong("enrollment_id"),
                rs.getLong("student_id"),
                rs.getString("student_no"),
                rs.getString("student_name"),
                rs.getString("attendance_status"),
                rs.getString("remark"),
                nullableLong(rs.getObject("recorded_by_user_id")),
                rs.getObject("recorded_at", LocalDateTime.class)
        ), studentId);
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
