package org.example.studentaffairsmanagementsystem.offering.repository;

import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class OfferingRepository {
    private final JdbcTemplate jdbc;

    public OfferingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String OFFERING_SELECT = """
            SELECT o.offering_id,o.offering_code,o.course_id,c.course_code,c.course_name,
                   o.term_id,t.term_code,t.term_name,o.teacher_id,te.teacher_no,te.teacher_name,
                   o.target_class_id,cg.class_code AS target_class_code,cg.class_name AS target_class_name,
                   o.capacity,
                   (SELECT COUNT(*) FROM enrollment e
                     WHERE e.offering_id=o.offering_id AND e.status='ACTIVE') AS active_count,
                   o.capacity-(SELECT COUNT(*) FROM enrollment e
                                WHERE e.offering_id=o.offering_id AND e.status='ACTIVE') AS seats_left,
                   o.status,
                   o.enroll_open_at,o.enroll_close_at,o.drop_deadline
              FROM course_offering o
              JOIN course c ON c.course_id=o.course_id
              JOIN academic_term t ON t.term_id=o.term_id
              JOIN teacher te ON te.teacher_id=o.teacher_id
              LEFT JOIN class_group cg ON cg.class_id=o.target_class_id
            """;

    private static final RowMapper<OfferingModels.Offering> OFFERING_MAPPER = (rs, i) ->
            new OfferingModels.Offering(
                    rs.getLong("offering_id"),
                    rs.getString("offering_code"),
                    rs.getLong("course_id"),
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getLong("term_id"),
                    rs.getString("term_code"),
                    rs.getString("term_name"),
                    rs.getLong("teacher_id"),
                    rs.getString("teacher_no"),
                    rs.getString("teacher_name"),
                    nullableLong(rs.getObject("target_class_id")),
                    rs.getString("target_class_code"),
                    rs.getString("target_class_name"),
                    rs.getInt("capacity"),
                    rs.getLong("active_count"),
                    rs.getLong("seats_left"),
                    rs.getString("status"),
                    rs.getTimestamp("enroll_open_at").toLocalDateTime(),
                    rs.getTimestamp("enroll_close_at").toLocalDateTime(),
                    rs.getTimestamp("drop_deadline").toLocalDateTime()
            );

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    public List<OfferingModels.Offering> findOfferings(
            Long termId, Long courseId, String status, Long teacherId
    ) {
        StringBuilder sql = new StringBuilder(OFFERING_SELECT).append(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            sql.append(" AND o.term_id=?");
            args.add(termId);
        }
        if (courseId != null) {
            sql.append(" AND o.course_id=?");
            args.add(courseId);
        }
        if (status != null) {
            sql.append(" AND o.status=?");
            args.add(status);
        }
        if (teacherId != null) {
            sql.append(" AND o.teacher_id=?");
            args.add(teacherId);
        }
        sql.append(" ORDER BY t.start_date DESC,c.course_code,o.offering_id");
        return jdbc.query(sql.toString(), OFFERING_MAPPER, args.toArray());
    }

    public Optional<OfferingModels.Offering> findOffering(long offeringId) {
        List<OfferingModels.Offering> rows = jdbc.query(
                OFFERING_SELECT + " WHERE o.offering_id=?",
                OFFERING_MAPPER,
                offeringId
        );
        return rows.stream().findFirst();
    }

    public Optional<OfferingModels.OfferingLock> lockOffering(long offeringId) {
        List<OfferingModels.OfferingLock> rows = jdbc.query("""
                SELECT o.offering_id,o.course_id,c.status AS course_status,
                       o.term_id,t.status AS term_status,o.teacher_id,te.status AS teacher_status,
                       o.target_class_id,cg.status AS target_class_status,o.capacity,o.status,
                       o.enroll_open_at,o.enroll_close_at,o.drop_deadline
                  FROM course_offering o
                  JOIN course c ON c.course_id=o.course_id
                  JOIN academic_term t ON t.term_id=o.term_id
                  JOIN teacher te ON te.teacher_id=o.teacher_id
                  LEFT JOIN class_group cg ON cg.class_id=o.target_class_id
                 WHERE o.offering_id=? FOR UPDATE
                """, (rs, i) -> new OfferingModels.OfferingLock(
                rs.getLong("offering_id"),
                rs.getLong("course_id"),
                rs.getString("course_status"),
                rs.getLong("term_id"),
                rs.getString("term_status"),
                rs.getLong("teacher_id"),
                rs.getString("teacher_status"),
                nullableLong(rs.getObject("target_class_id")),
                rs.getString("target_class_status"),
                rs.getInt("capacity"),
                rs.getString("status"),
                rs.getTimestamp("enroll_open_at").toLocalDateTime(),
                rs.getTimestamp("enroll_close_at").toLocalDateTime(),
                rs.getTimestamp("drop_deadline").toLocalDateTime()
        ), offeringId);
        return rows.stream().findFirst();
    }

    public long insertOffering(
            String code, long courseId, long termId, long teacherId, Long targetClassId,
            int capacity, String status, LocalDateTime open, LocalDateTime close,
            LocalDateTime drop, long createdBy
    ) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO course_offering(
                        offering_code,course_id,term_id,teacher_id,target_class_id,capacity,status,
                        enroll_open_at,enroll_close_at,drop_deadline,created_by_user_id,created_at,updated_at
                    ) VALUES(?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, code);
            statement.setLong(2, courseId);
            statement.setLong(3, termId);
            statement.setLong(4, teacherId);
            if (targetClassId == null) {
                statement.setNull(5, java.sql.Types.BIGINT);
            } else {
                statement.setLong(5, targetClassId);
            }
            statement.setInt(6, capacity);
            statement.setString(7, status);
            statement.setTimestamp(8, Timestamp.valueOf(open));
            statement.setTimestamp(9, Timestamp.valueOf(close));
            statement.setTimestamp(10, Timestamp.valueOf(drop));
            statement.setLong(11, createdBy);
            return statement;
        }, holder);
        Number key = holder.getKey();
        if (key == null) {
            throw new IllegalStateException("Offering insert did not return an id");
        }
        return key.longValue();
    }

    public boolean activeReferenceExists(String table, String idColumn, long id) {
        if (!List.of("course", "teacher", "class_group").contains(table)) {
            throw new IllegalArgumentException("Unsupported reference lookup");
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + idColumn + "=? AND status='ACTIVE'",
                Integer.class,
                id
        );
        return count != null && count > 0;
    }

    public boolean termCanAcceptOfferings(long termId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM academic_term
                 WHERE term_id=? AND status IN ('PLANNED','ACTIVE')
                """, Integer.class, termId);
        return count != null && count > 0;
    }

    public Optional<LocalDate[]> findOfferingTermDates(long offeringId) {
        List<LocalDate[]> rows = jdbc.query("""
                SELECT t.start_date,t.end_date
                  FROM course_offering o JOIN academic_term t ON t.term_id=o.term_id
                 WHERE o.offering_id=?
                """, (rs, i) -> new LocalDate[]{
                rs.getDate("start_date").toLocalDate(),
                rs.getDate("end_date").toLocalDate()
        }, offeringId);
        return rows.stream().findFirst();
    }

    public int activeEnrollmentCount(long offeringId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM enrollment WHERE offering_id=? AND status='ACTIVE'
                """, Integer.class, offeringId);
        return count == null ? 0 : count;
    }

    public void updateCapacity(long offeringId, int capacity) {
        jdbc.update("""
                UPDATE course_offering SET capacity=?,updated_at=CURRENT_TIMESTAMP
                 WHERE offering_id=?
                """, capacity, offeringId);
    }

    public void updateStatus(long offeringId, String status) {
        jdbc.update("""
                UPDATE course_offering SET status=?,updated_at=CURRENT_TIMESTAMP
                 WHERE offering_id=?
                """, status, offeringId);
    }

    public Optional<OfferingModels.StudentEligibility> findStudentEligibility(long studentId) {
        List<OfferingModels.StudentEligibility> rows = jdbc.query("""
                SELECT student_id,class_id,status FROM student WHERE student_id=?
                """, (rs, i) -> new OfferingModels.StudentEligibility(
                rs.getLong("student_id"),
                rs.getLong("class_id"),
                rs.getString("status")
        ), studentId);
        return rows.stream().findFirst();
    }

    public Optional<OfferingModels.EnrollmentLock> lockEnrollment(
            long studentId, long offeringId
    ) {
        List<OfferingModels.EnrollmentLock> rows = jdbc.query("""
                SELECT enrollment_id,student_id,offering_id,status
                  FROM enrollment WHERE student_id=? AND offering_id=? FOR UPDATE
                """, (rs, i) -> new OfferingModels.EnrollmentLock(
                rs.getLong("enrollment_id"),
                rs.getLong("student_id"),
                rs.getLong("offering_id"),
                rs.getString("status")
        ), studentId, offeringId);
        return rows.stream().findFirst();
    }

    public Optional<OfferingModels.EnrollmentLock> lockEnrollment(long enrollmentId) {
        List<OfferingModels.EnrollmentLock> rows = jdbc.query("""
                SELECT enrollment_id,student_id,offering_id,status
                  FROM enrollment WHERE enrollment_id=? FOR UPDATE
                """, (rs, i) -> new OfferingModels.EnrollmentLock(
                rs.getLong("enrollment_id"),
                rs.getLong("student_id"),
                rs.getLong("offering_id"),
                rs.getString("status")
        ), enrollmentId);
        return rows.stream().findFirst();
    }

    public Optional<OfferingModels.EnrollmentContext> findEnrollmentContext(long enrollmentId) {
        List<OfferingModels.EnrollmentContext> rows = jdbc.query("""
                SELECT e.enrollment_id,e.student_id,e.offering_id,o.teacher_id,
                       e.status AS enrollment_status,s.status AS student_status
                  FROM enrollment e
                  JOIN course_offering o ON o.offering_id=e.offering_id
                  JOIN student s ON s.student_id=e.student_id
                 WHERE e.enrollment_id=?
                """, (rs, i) -> new OfferingModels.EnrollmentContext(
                rs.getLong("enrollment_id"),
                rs.getLong("student_id"),
                rs.getLong("offering_id"),
                rs.getLong("teacher_id"),
                rs.getString("enrollment_status"),
                rs.getString("student_status")
        ), enrollmentId);
        return rows.stream().findFirst();
    }

    public long insertEnrollment(long studentId, long offeringId) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO enrollment(
                        student_id,offering_id,status,enrolled_at,dropped_at,created_at,updated_at
                    ) VALUES(?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, studentId);
            statement.setLong(2, offeringId);
            return statement;
        }, holder);
        Number key = holder.getKey();
        if (key == null) {
            throw new IllegalStateException("Enrollment insert did not return an id");
        }
        return key.longValue();
    }

    public void restoreEnrollment(long enrollmentId) {
        jdbc.update("""
                UPDATE enrollment
                   SET status='ACTIVE',enrolled_at=CURRENT_TIMESTAMP,dropped_at=NULL,
                       updated_at=CURRENT_TIMESTAMP
                 WHERE enrollment_id=?
                """, enrollmentId);
    }

    public boolean hasGrade(long enrollmentId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM grade_record WHERE enrollment_id=?
                """, Integer.class, enrollmentId);
        return count != null && count > 0;
    }

    public boolean hasBlockingAttendance(long enrollmentId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM attendance_record ar
                  JOIN attendance_session s ON s.session_id=ar.session_id
                 WHERE ar.enrollment_id=?
                   AND (s.status='COMPLETED' OR (s.status='DRAFT' AND ar.attendance_status IS NOT NULL))
                """, Integer.class, enrollmentId);
        return count != null && count > 0;
    }

    public int deleteEmptyDraftAttendance(long enrollmentId) {
        return jdbc.update("""
                DELETE ar FROM attendance_record ar
                JOIN attendance_session s ON s.session_id=ar.session_id
                 WHERE ar.enrollment_id=? AND s.status='DRAFT' AND ar.attendance_status IS NULL
                """, enrollmentId);
    }

    public void markDropped(long enrollmentId) {
        jdbc.update("""
                UPDATE enrollment
                   SET status='DROPPED',dropped_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
                 WHERE enrollment_id=?
                """, enrollmentId);
    }

    public List<OfferingModels.RosterMember> findRoster(long offeringId) {
        return jdbc.query("""
                SELECT e.enrollment_id,e.student_id,s.student_no,s.student_name,
                       cg.class_code,cg.class_name,e.status AS enrollment_status,e.enrolled_at
                  FROM enrollment e
                  JOIN student s ON s.student_id=e.student_id
                  JOIN class_group cg ON cg.class_id=s.class_id
                 WHERE e.offering_id=? AND e.status='ACTIVE'
                 ORDER BY s.student_no
                """, (rs, i) -> new OfferingModels.RosterMember(
                rs.getLong("enrollment_id"),
                rs.getLong("student_id"),
                rs.getString("student_no"),
                rs.getString("student_name"),
                rs.getString("class_code"),
                rs.getString("class_name"),
                rs.getString("enrollment_status"),
                rs.getTimestamp("enrolled_at").toLocalDateTime()
        ), offeringId);
    }

    public List<OfferingModels.OpenOffering> findOpenForStudent(long studentId) {
        return jdbc.query("""
                SELECT o.offering_id,o.offering_code,c.course_code,c.course_name,t.term_name,
                       o.capacity,
                       (SELECT COUNT(*) FROM enrollment e2
                         WHERE e2.offering_id=o.offering_id AND e2.status='ACTIVE') AS active_count,
                       o.capacity-(SELECT COUNT(*) FROM enrollment e2
                                    WHERE e2.offering_id=o.offering_id AND e2.status='ACTIVE') AS seats_left,
                       o.enroll_open_at,o.enroll_close_at,o.drop_deadline
                  FROM course_offering o
                  JOIN course c ON c.course_id=o.course_id
                  JOIN academic_term t ON t.term_id=o.term_id
                  JOIN teacher te ON te.teacher_id=o.teacher_id
                  JOIN student s ON s.student_id=?
                  LEFT JOIN class_group cg ON cg.class_id=o.target_class_id
                 WHERE o.status='OPEN'
                   AND CURRENT_TIMESTAMP BETWEEN o.enroll_open_at AND o.enroll_close_at
                   AND c.status='ACTIVE' AND t.status<>'COMPLETED' AND te.status='ACTIVE'
                   AND s.status='ACTIVE' AND (cg.status IS NULL OR cg.status='ACTIVE')
                   AND (o.target_class_id IS NULL OR o.target_class_id=s.class_id)
                   AND NOT EXISTS(
                       SELECT 1 FROM enrollment me
                        WHERE me.offering_id=o.offering_id AND me.student_id=s.student_id
                          AND me.status='ACTIVE')
                   AND (SELECT COUNT(*) FROM enrollment e3
                         WHERE e3.offering_id=o.offering_id AND e3.status='ACTIVE')<o.capacity
                 ORDER BY t.start_date,c.course_code,o.offering_id
                """, (rs, i) -> new OfferingModels.OpenOffering(
                rs.getLong("offering_id"),
                rs.getString("offering_code"),
                rs.getString("course_code"),
                rs.getString("course_name"),
                rs.getString("term_name"),
                rs.getInt("capacity"),
                rs.getLong("active_count"),
                rs.getLong("seats_left"),
                rs.getTimestamp("enroll_open_at").toLocalDateTime(),
                rs.getTimestamp("enroll_close_at").toLocalDateTime(),
                rs.getTimestamp("drop_deadline").toLocalDateTime()
        ), studentId);
    }

    public int cancelDraftSessions(long offeringId) {
        return jdbc.update("""
                UPDATE attendance_session
                   SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP
                 WHERE offering_id=? AND status='DRAFT'
                """, offeringId);
    }

    public int dropActiveEnrollments(long offeringId) {
        return jdbc.update("""
                UPDATE enrollment
                   SET status='DROPPED',dropped_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
                 WHERE offering_id=? AND status='ACTIVE'
                """, offeringId);
    }

    public int gradeCount(long offeringId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM grade_record gr
                  JOIN enrollment e ON e.enrollment_id=gr.enrollment_id
                 WHERE e.offering_id=?
                """, Integer.class, offeringId);
        return count == null ? 0 : count;
    }

    public int completedSessionCount(long offeringId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM attendance_session
                 WHERE offering_id=? AND status='COMPLETED'
                """, Integer.class, offeringId);
        return count == null ? 0 : count;
    }

    public int sessionCount(long offeringId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM attendance_session WHERE offering_id=?
                """, Integer.class, offeringId);
        return count == null ? 0 : count;
    }

    public int enrollmentCount(long offeringId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM enrollment WHERE offering_id=?
                """, Integer.class, offeringId);
        return count == null ? 0 : count;
    }
}
