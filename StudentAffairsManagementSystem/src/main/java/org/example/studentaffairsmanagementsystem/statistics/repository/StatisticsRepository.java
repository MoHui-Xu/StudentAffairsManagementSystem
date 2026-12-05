package org.example.studentaffairsmanagementsystem.statistics.repository;

import org.example.studentaffairsmanagementsystem.statistics.entity.StatisticsModels;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
public class StatisticsRepository {
    private final JdbcTemplate jdbc;

    public StatisticsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<StatisticsModels.StudentCount> STUDENT_COUNT_MAPPER = (rs, i) ->
            new StatisticsModels.StudentCount(
                    rs.getLong("college_id"),
                    rs.getString("college_name"),
                    rs.getLong("major_id"),
                    rs.getString("major_name"),
                    rs.getLong("class_id"),
                    rs.getString("class_name"),
                    rs.getLong("student_count")
            );

    private static final RowMapper<StatisticsModels.OfferingStatistics> OFFERING_STAT_MAPPER = (rs, i) ->
            new StatisticsModels.OfferingStatistics(
                    rs.getLong("offering_id"),
                    rs.getString("offering_code"),
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getLong("active_enrollment_count"),
                    rs.getLong("published_grade_count"),
                    rs.getBigDecimal("average_final_score"),
                    rs.getLong("passed_count"),
                    rs.getBigDecimal("pass_rate")
            );

    private static final RowMapper<StatisticsModels.CoursePerformance> PERFORMANCE_MAPPER = (rs, i) ->
            new StatisticsModels.CoursePerformance(
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getLong("published_count"),
                    rs.getBigDecimal("average_score"),
                    rs.getLong("passed_count"),
                    rs.getBigDecimal("pass_rate_percent")
            );

    private static final RowMapper<StatisticsModels.StudentRanking> RANKING_MAPPER = (rs, i) ->
            new StatisticsModels.StudentRanking(
                    rs.getLong("offering_id"),
                    rs.getLong("student_id"),
                    rs.getString("student_no"),
                    rs.getString("student_name"),
                    rs.getBigDecimal("final_score"),
                    rs.getLong("class_rank")
            );

    private static final RowMapper<StatisticsModels.AttendanceTrend> TREND_MAPPER = (rs, i) ->
            new StatisticsModels.AttendanceTrend(
                    rs.getLong("session_id"),
                    rs.getDate("session_date").toLocalDate(),
                    rs.getInt("session_no"),
                    rs.getLong("present_count"),
                    rs.getLong("late_count"),
                    rs.getLong("leave_count"),
                    rs.getLong("absent_count")
            );

    private static final RowMapper<StatisticsModels.WarningSummary> WARNING_MAPPER = (rs, i) ->
            new StatisticsModels.WarningSummary(
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getString("warning_type"),
                    rs.getString("severity"),
                    rs.getLong("warning_count")
            );

    public List<StatisticsModels.StudentCount> studentCounts() {
        return jdbc.query("""
                SELECT c.college_id,c.college_name,m.major_id,m.major_name,
                       cg.class_id,cg.class_name,COUNT(s.student_id) AS student_count
                  FROM college c
                  LEFT JOIN major m ON m.college_id=c.college_id
                  LEFT JOIN class_group cg ON cg.major_id=m.major_id
                  LEFT JOIN student s ON s.class_id=cg.class_id AND s.status='ACTIVE'
                 GROUP BY c.college_id,c.college_name,m.major_id,m.major_name,
                          cg.class_id,cg.class_name
                 ORDER BY c.college_name,m.major_name,cg.class_name
                """, STUDENT_COUNT_MAPPER);
    }

    public List<StatisticsModels.OfferingStatistics> offeringStatistics(
            Long termId, Long teacherId
    ) {
        StringBuilder sql = new StringBuilder("""
                SELECT v.offering_id,v.offering_code,v.course_code,v.course_name,
                       v.active_enrollment_count,v.published_grade_count,
                       v.average_final_score,v.passed_count,v.pass_rate
                  FROM v_course_statistics v
                  JOIN course_offering o ON o.offering_id=v.offering_id
                 WHERE 1=1
                """);
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            sql.append(" AND o.term_id=?");
            args.add(termId);
        }
        if (teacherId != null) {
            sql.append(" AND o.teacher_id=?");
            args.add(teacherId);
        }
        sql.append(" ORDER BY v.course_code,v.offering_code");
        return jdbc.query(sql.toString(), OFFERING_STAT_MAPPER, args.toArray());
    }

    public List<StatisticsModels.CoursePerformance> coursePerformance(
            long termId, Long teacherId
    ) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.course_code,c.course_name,COUNT(gr.grade_id) AS published_count,
                       ROUND(AVG(gr.final_score),2) AS average_score,
                       SUM(CASE WHEN gr.final_score>=60 THEN 1 ELSE 0 END) AS passed_count,
                       ROUND(100*SUM(CASE WHEN gr.final_score>=60 THEN 1 ELSE 0 END)
                             /NULLIF(COUNT(gr.grade_id),0),2) AS pass_rate_percent
                  FROM course_offering o
                  JOIN course c ON c.course_id=o.course_id
                  LEFT JOIN enrollment e ON e.offering_id=o.offering_id AND e.status='ACTIVE'
                  LEFT JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
                                           AND gr.publication_status='PUBLISHED'
                 WHERE o.term_id=?
                """);
        List<Object> args = new ArrayList<>();
        args.add(termId);
        if (teacherId != null) {
            sql.append(" AND o.teacher_id=?");
            args.add(teacherId);
        }
        sql.append(" GROUP BY c.course_id,c.course_code,c.course_name ORDER BY c.course_code");
        return jdbc.query(sql.toString(), PERFORMANCE_MAPPER, args.toArray());
    }

    public List<StatisticsModels.StudentRanking> studentRanking(
            long offeringId, Long studentId
    ) {
        StringBuilder sql = new StringBuilder("""
                WITH ranked AS (
                    SELECT o.offering_id,s.student_id,s.student_no,s.student_name,gr.final_score,
                           DENSE_RANK() OVER (
                             PARTITION BY o.offering_id ORDER BY gr.final_score DESC
                           ) AS class_rank
                      FROM course_offering o
                      JOIN enrollment e ON e.offering_id=o.offering_id AND e.status='ACTIVE'
                      JOIN student s ON s.student_id=e.student_id
                      JOIN grade_record gr ON gr.enrollment_id=e.enrollment_id
                                           AND gr.publication_status='PUBLISHED'
                     WHERE o.offering_id=?
                )
                SELECT * FROM ranked
                """);
        List<Object> args = new ArrayList<>();
        args.add(offeringId);
        if (studentId != null) {
            sql.append(" WHERE student_id=?");
            args.add(studentId);
        }
        sql.append(" ORDER BY class_rank,student_no");
        return jdbc.query(sql.toString(), RANKING_MAPPER, args.toArray());
    }

    public List<StatisticsModels.AttendanceTrend> attendanceTrends(long offeringId) {
        return jdbc.query("""
                SELECT s.session_id,s.session_date,s.session_no,
                       SUM(CASE WHEN ar.attendance_status='PRESENT' THEN 1 ELSE 0 END) AS present_count,
                       SUM(CASE WHEN ar.attendance_status='LATE' THEN 1 ELSE 0 END) AS late_count,
                       SUM(CASE WHEN ar.attendance_status='LEAVE' THEN 1 ELSE 0 END) AS leave_count,
                       SUM(CASE WHEN ar.attendance_status='ABSENT' THEN 1 ELSE 0 END) AS absent_count
                  FROM attendance_session s
                  LEFT JOIN attendance_record ar ON ar.session_id=s.session_id
                 WHERE s.offering_id=? AND s.status='COMPLETED'
                 GROUP BY s.session_id,s.session_date,s.session_no
                 ORDER BY s.session_date,s.session_no,s.session_id
                """, TREND_MAPPER, offeringId);
    }

    public List<StatisticsModels.WarningSummary> warningSummary(Long teacherId) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.course_code,c.course_name,r.warning_type,w.severity,
                       COUNT(*) AS warning_count
                  FROM warning_record w
                  JOIN warning_rule r ON r.rule_id=w.rule_id
                  JOIN enrollment e ON e.enrollment_id=w.enrollment_id
                  JOIN course_offering o ON o.offering_id=e.offering_id
                  JOIN course c ON c.course_id=o.course_id
                 WHERE w.trigger_status='ACTIVE'
                """);
        List<Object> args = new ArrayList<>();
        if (teacherId != null) {
            sql.append(" AND o.teacher_id=?");
            args.add(teacherId);
        }
        sql.append("""
                 GROUP BY c.course_code,c.course_name,r.warning_type,w.severity
                 ORDER BY warning_count DESC,c.course_code,w.severity
                """);
        return jdbc.query(sql.toString(), WARNING_MAPPER, args.toArray());
    }
}
