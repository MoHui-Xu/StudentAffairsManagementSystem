package org.example.studentaffairsmanagementsystem.warning.repository;

import org.example.studentaffairsmanagementsystem.warning.entity.WarningModels;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class WarningRepository {
    private final JdbcTemplate jdbc;

    public WarningRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<WarningModels.Rule> RULE_MAPPER = (rs, i) ->
            new WarningModels.Rule(
                    rs.getLong("rule_id"),
                    rs.getString("rule_code"),
                    rs.getString("rule_name"),
                    rs.getString("warning_type"),
                    rs.getString("scope_type"),
                    nullableLong(rs.getObject("course_id")),
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getBigDecimal("threshold_value"),
                    rs.getInt("rule_version"),
                    rs.getString("severity"),
                    rs.getBoolean("enabled"),
                    rs.getTimestamp("effective_from").toLocalDateTime(),
                    rs.getObject("effective_to", LocalDateTime.class)
            );

    private static final RowMapper<WarningModels.WarningRow> WARNING_MAPPER = (rs, i) ->
            new WarningModels.WarningRow(
                    rs.getLong("warning_id"),
                    rs.getLong("enrollment_id"),
                    rs.getLong("rule_id"),
                    rs.getString("rule_code"),
                    rs.getString("rule_name"),
                    rs.getString("warning_type"),
                    rs.getLong("student_id"),
                    rs.getString("student_no"),
                    rs.getString("student_name"),
                    rs.getLong("offering_id"),
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getString("term_name"),
                    rs.getBigDecimal("threshold_snapshot"),
                    rs.getBigDecimal("actual_value"),
                    rs.getString("reason_snapshot"),
                    rs.getString("severity"),
                    rs.getString("trigger_status"),
                    rs.getString("handling_status"),
                    rs.getTimestamp("triggered_at").toLocalDateTime(),
                    rs.getTimestamp("last_matched_at").toLocalDateTime(),
                    rs.getObject("resolved_at", LocalDateTime.class),
                    nullableLong(rs.getObject("handled_by_user_id")),
                    rs.getObject("handled_at", LocalDateTime.class)
            );

    public List<WarningModels.Rule> findRules() {
        return jdbc.query("""
                SELECT r.rule_id,r.rule_code,r.rule_name,r.warning_type,r.scope_type,
                       r.course_id,c.course_code,c.course_name,r.threshold_value,r.rule_version,
                       r.severity,r.enabled,r.effective_from,r.effective_to
                  FROM warning_rule r LEFT JOIN course c ON c.course_id=r.course_id
                 ORDER BY r.rule_code
                """, RULE_MAPPER);
    }

    public long insertRule(
            String code, String name, String type, String scope, Long courseId,
            BigDecimal threshold, String severity, boolean enabled,
            LocalDateTime from, LocalDateTime to
    ) {
        org.springframework.jdbc.support.KeyHolder holder =
                new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            java.sql.PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO warning_rule(
                        rule_code,rule_name,warning_type,scope_type,course_id,threshold_value,
                        rule_version,severity,enabled,effective_from,effective_to,created_at,updated_at
                    ) VALUES(?,?,?,?,?,?,1,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, java.sql.Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, code);
            statement.setString(2, name);
            statement.setString(3, type);
            statement.setString(4, scope);
            if (courseId == null) {
                statement.setNull(5, Types.BIGINT);
            } else {
                statement.setLong(5, courseId);
            }
            statement.setBigDecimal(6, threshold);
            statement.setString(7, severity);
            statement.setBoolean(8, enabled);
            statement.setObject(9, from);
            statement.setObject(10, to);
            return statement;
        }, holder);
        Number key = holder.getKey();
        if (key == null) {
            throw new IllegalStateException("Rule insert did not return an id");
        }
        return key.longValue();
    }

    public Optional<WarningModels.Rule> lockRule(long ruleId) {
        List<WarningModels.Rule> rows = jdbc.query("""
                SELECT r.rule_id,r.rule_code,r.rule_name,r.warning_type,r.scope_type,
                       r.course_id,c.course_code,c.course_name,r.threshold_value,r.rule_version,
                       r.severity,r.enabled,r.effective_from,r.effective_to
                  FROM warning_rule r LEFT JOIN course c ON c.course_id=r.course_id
                 WHERE r.rule_id=? FOR UPDATE
                """, RULE_MAPPER, ruleId);
        return rows.stream().findFirst();
    }

    public void updateRule(
            long ruleId, String name, BigDecimal threshold, String severity,
            boolean enabled, LocalDateTime from, LocalDateTime to, int version
    ) {
        jdbc.update("""
                UPDATE warning_rule
                   SET rule_name=?,threshold_value=?,severity=?,enabled=?,
                       effective_from=?,effective_to=?,rule_version=?,updated_at=CURRENT_TIMESTAMP
                 WHERE rule_id=?
                """, name, threshold, severity, enabled, from, to, version, ruleId);
    }

    public long acquireWarningLock() {
        Long value = jdbc.queryForObject(
                "SELECT GET_LOCK('sams_academic_warning_refresh',30)", Long.class
        );
        if (value == null || value != 1L) {
            throw org.example.studentaffairsmanagementsystem.common.BusinessException.conflict(
                    "E_WARNING_REFRESH_LOCK_TIMEOUT", "预警规则正在刷新，请稍后重试"
            );
        }
        return value;
    }

    public void releaseWarningLock() {
        jdbc.queryForObject(
                "SELECT RELEASE_LOCK('sams_academic_warning_refresh')", Long.class
        );
    }

    public List<WarningModels.WarningRow> findWarnings(Long teacherId, Long studentId) {
        StringBuilder sql = new StringBuilder("""
                SELECT w.warning_id,w.enrollment_id,w.rule_id,r.rule_code,r.rule_name,r.warning_type,
                       s.student_id,s.student_no,s.student_name,o.offering_id,c.course_code,c.course_name,
                       t.term_name,w.threshold_snapshot,w.actual_value,w.reason_snapshot,w.severity,
                       w.trigger_status,w.handling_status,w.triggered_at,w.last_matched_at,w.resolved_at,
                       w.handled_by_user_id,w.handled_at
                  FROM warning_record w
                  JOIN warning_rule r ON r.rule_id=w.rule_id
                  JOIN enrollment e ON e.enrollment_id=w.enrollment_id
                  JOIN student s ON s.student_id=e.student_id
                  JOIN course_offering o ON o.offering_id=e.offering_id
                  JOIN course c ON c.course_id=o.course_id
                  JOIN academic_term t ON t.term_id=o.term_id
                 WHERE 1=1
                """);
        List<Object> args = new ArrayList<>();
        if (teacherId != null) {
            sql.append(" AND o.teacher_id=?");
            args.add(teacherId);
        }
        if (studentId != null) {
            sql.append(" AND e.student_id=?");
            args.add(studentId);
        }
        sql.append(" ORDER BY w.trigger_status,w.severity,s.student_no,c.course_code,w.triggered_at DESC");
        return jdbc.query(sql.toString(), WARNING_MAPPER, args.toArray());
    }

    public Optional<WarningModels.WarningLock> lockWarning(long warningId) {
        List<WarningModels.WarningLock> rows = jdbc.query("""
                SELECT w.warning_id,e.student_id,o.teacher_id,w.trigger_status
                  FROM warning_record w
                  JOIN enrollment e ON e.enrollment_id=w.enrollment_id
                  JOIN course_offering o ON o.offering_id=e.offering_id
                 WHERE w.warning_id=? FOR UPDATE
                """, (rs, i) -> new WarningModels.WarningLock(
                rs.getLong("warning_id"),
                rs.getLong("teacher_id"),
                rs.getLong("student_id"),
                rs.getString("trigger_status")
        ), warningId);
        return rows.stream().findFirst();
    }

    public void updateHandling(long warningId, String handlingStatus, Long handlerUserId) {
        LocalDateTime handledAt = "PROCESSED".equals(handlingStatus)
                ? ValidationSupport.businessNow()
                : null;
        jdbc.update("""
                UPDATE warning_record
                   SET handling_status=?,handled_by_user_id=?,handled_at=?,updated_at=CURRENT_TIMESTAMP
                 WHERE warning_id=?
                """, handlingStatus, "OPEN".equals(handlingStatus) ? null : handlerUserId,
                handledAt, warningId);
    }

    public WarningModels.RefreshResult refreshWarnings(Long termId) {
        return jdbc.execute((ConnectionCallback<WarningModels.RefreshResult>) connection ->
                callRefresh(connection, termId));
    }

    private WarningModels.RefreshResult callRefresh(Connection connection, Long termId)
            throws java.sql.SQLException {
        if (!connection.getAutoCommit()) {
            connection.setAutoCommit(true);
        }
        try (CallableStatement statement =
                     connection.prepareCall("CALL sp_refresh_academic_warnings(?)")) {
            if (termId == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, termId);
            }
            boolean hasResult = statement.execute();
            if (!hasResult) {
                throw new IllegalStateException("Warning procedure returned no result");
            }
            try (ResultSet rs = statement.getResultSet()) {
                if (rs == null || !rs.next()) {
                    throw new IllegalStateException("Warning procedure returned an empty result");
                }
                return new WarningModels.RefreshResult(
                        nullableLong(rs.getObject("scope_term_id")),
                        rs.getObject("started_at", LocalDateTime.class),
                        rs.getObject("completed_at", LocalDateTime.class),
                        rs.getObject("evaluation_time", LocalDateTime.class),
                        rs.getInt("hit_total"),
                        rs.getInt("inserted_count"),
                        rs.getInt("updated_count"),
                        rs.getInt("reactivated_count"),
                        rs.getInt("resolved_count"),
                        rs.getInt("unchanged_count")
                );
            }
        }
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
