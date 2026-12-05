package org.example.studentaffairsmanagementsystem.grade.repository;

import org.example.studentaffairsmanagementsystem.grade.entity.GradeModels;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class GradeRepository {
    private final JdbcTemplate jdbc;

    public GradeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<GradeModels.GradeRow> GRADE_MAPPER = (rs, i) ->
            new GradeModels.GradeRow(
                    nullableLong(rs.getObject("grade_id")),
                    rs.getLong("enrollment_id"),
                    rs.getLong("student_id"),
                    rs.getString("student_no"),
                    rs.getString("student_name"),
                    rs.getLong("offering_id"),
                    rs.getString("offering_code"),
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getString("term_name"),
                    rs.getBigDecimal("usual_score"),
                    rs.getBigDecimal("exam_score"),
                    rs.getBigDecimal("final_score"),
                    rs.getString("publication_status"),
                    rs.getObject("published_at", LocalDateTime.class)
            );

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    public List<GradeModels.GradeRow> findByOffering(long offeringId) {
        return jdbc.query("""
                SELECT gr.grade_id,e.enrollment_id,e.student_id,s.student_no,s.student_name,
                       o.offering_id,o.offering_code,c.course_code,c.course_name,t.term_name,
                       gr.usual_score,gr.exam_score,gr.final_score,gr.publication_status,gr.published_at
                  FROM enrollment e
                  JOIN student s ON s.student_id=e.student_id
                  JOIN course_offering o ON o.offering_id=e.offering_id
                  JOIN course c ON c.course_id=o.course_id
                  JOIN academic_term t ON t.term_id=o.term_id
                  LEFT JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
                 WHERE e.offering_id=? AND e.status='ACTIVE'
                 ORDER BY s.student_no
                """, GRADE_MAPPER, offeringId);
    }

    public Optional<GradeModels.GradeRow> findOne(long enrollmentId) {
        List<GradeModels.GradeRow> rows = jdbc.query("""
                SELECT gr.grade_id,e.enrollment_id,e.student_id,s.student_no,s.student_name,
                       o.offering_id,o.offering_code,c.course_code,c.course_name,t.term_name,
                       gr.usual_score,gr.exam_score,gr.final_score,gr.publication_status,gr.published_at
                  FROM enrollment e
                  JOIN student s ON s.student_id=e.student_id
                  JOIN course_offering o ON o.offering_id=e.offering_id
                  JOIN course c ON c.course_id=o.course_id
                  JOIN academic_term t ON t.term_id=o.term_id
                  LEFT JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
                 WHERE e.enrollment_id=?
                """, GRADE_MAPPER, enrollmentId);
        return rows.stream().findFirst();
    }

    public List<Long> lockGradeRow(long enrollmentId) {
        return jdbc.queryForList("""
                SELECT grade_id FROM grade_record WHERE enrollment_id=? FOR UPDATE
                """, Long.class, enrollmentId);
    }

    public List<GradeModels.GradeRow> findPublishedForStudent(long studentId) {
        return jdbc.query("""
                SELECT gr.grade_id,e.enrollment_id,e.student_id,s.student_no,s.student_name,
                       o.offering_id,o.offering_code,c.course_code,c.course_name,t.term_name,
                       gr.usual_score,gr.exam_score,gr.final_score,gr.publication_status,gr.published_at
                  FROM grade_record gr
                  JOIN enrollment e ON e.enrollment_id=gr.enrollment_id
                  JOIN student s ON s.student_id=e.student_id
                  JOIN course_offering o ON o.offering_id=e.offering_id
                  JOIN course c ON c.course_id=o.course_id
                  JOIN academic_term t ON t.term_id=o.term_id
                 WHERE e.student_id=? AND gr.publication_status='PUBLISHED'
                   AND gr.final_score IS NOT NULL
                 ORDER BY t.start_date DESC,c.course_code
                """, GRADE_MAPPER, studentId);
    }

    public void insertDraft(
            long enrollmentId, BigDecimal usual, BigDecimal exam, long userId
    ) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO grade_record(
                        enrollment_id,usual_score,exam_score,publication_status,
                        entered_by_user_id,published_at,created_at,updated_at
                    ) VALUES(?,?,?,'DRAFT',?,NULL,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, enrollmentId);
            statement.setBigDecimal(2, usual);
            statement.setBigDecimal(3, exam);
            statement.setLong(4, userId);
            return statement;
        }, holder);
    }

    public void updateDraft(
            long enrollmentId, BigDecimal usual, BigDecimal exam, long userId
    ) {
        jdbc.update("""
                UPDATE grade_record
                   SET usual_score=?,exam_score=?,publication_status='DRAFT',
                       published_at=NULL,entered_by_user_id=?,updated_at=CURRENT_TIMESTAMP
                 WHERE enrollment_id=?
                """, usual, exam, userId, enrollmentId);
    }

    public int publish(long enrollmentId) {
        return jdbc.update("""
                UPDATE grade_record
                   SET publication_status='PUBLISHED',published_at=CURRENT_TIMESTAMP,
                       updated_at=CURRENT_TIMESTAMP
                 WHERE enrollment_id=? AND usual_score IS NOT NULL AND exam_score IS NOT NULL
                """, enrollmentId);
    }

    public int withdraw(long enrollmentId) {
        return jdbc.update("""
                UPDATE grade_record
                   SET publication_status='REVOKED',published_at=NULL,updated_at=CURRENT_TIMESTAMP
                 WHERE enrollment_id=?
                """, enrollmentId);
    }
}
