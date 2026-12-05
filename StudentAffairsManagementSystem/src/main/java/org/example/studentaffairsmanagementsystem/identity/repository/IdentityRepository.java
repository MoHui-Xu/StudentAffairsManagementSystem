package org.example.studentaffairsmanagementsystem.identity.repository;

import org.example.studentaffairsmanagementsystem.identity.entity.UserAccount;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class IdentityRepository {
    private final JdbcTemplate jdbc;

    public IdentityRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<UserAccount> USER_MAPPER = (rs, rowNum) -> new UserAccount(
            rs.getLong("user_id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getString("role_code"),
            rs.getString("status"),
            nullableLong(rs.getObject("student_id")),
            nullableLong(rs.getObject("teacher_id"))
    );

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    public Optional<UserAccount> findUserByUsername(String username) {
        List<UserAccount> rows = jdbc.query("""
                SELECT u.user_id,u.username,u.password_hash,u.status,r.role_code,
                       (SELECT s.student_id FROM student s WHERE s.user_id=u.user_id LIMIT 1) AS student_id,
                       (SELECT t.teacher_id FROM teacher t WHERE t.user_id=u.user_id LIMIT 1) AS teacher_id
                  FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id
                 WHERE u.username=?
                """, USER_MAPPER, username);
        return rows.stream().findFirst();
    }

    public Optional<UserAccount> findUserById(long userId) {
        List<UserAccount> rows = jdbc.query("""
                SELECT u.user_id,u.username,u.password_hash,u.status,r.role_code,
                       (SELECT s.student_id FROM student s WHERE s.user_id=u.user_id LIMIT 1) AS student_id,
                       (SELECT t.teacher_id FROM teacher t WHERE t.user_id=u.user_id LIMIT 1) AS teacher_id
                  FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id
                 WHERE u.user_id=?
                """, USER_MAPPER, userId);
        return rows.stream().findFirst();
    }

    public long roleId(String roleCode) {
        Long value = jdbc.queryForObject(
                "SELECT role_id FROM sys_role WHERE role_code=?",
                Long.class,
                roleCode
        );
        if (value == null) {
            throw new IllegalStateException("Missing role " + roleCode);
        }
        return value;
    }

    public boolean profileActive(String profileType, long profileId) {
        String sql = "STUDENT".equals(profileType)
                ? "SELECT COUNT(*) FROM student WHERE student_id=? AND status='ACTIVE'"
                : "SELECT COUNT(*) FROM teacher WHERE teacher_id=? AND status='ACTIVE'";
        Integer count = jdbc.queryForObject(sql, Integer.class, profileId);
        return count != null && count > 0;
    }

    public boolean usernameExists(String username) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE username=?",
                Integer.class,
                username
        );
        return count != null && count > 0;
    }

    public long insertUser(String username, String passwordHash, String roleCode) {
        long roleId = roleId(roleCode);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO sys_user(username,password_hash,role_id,status,created_at,updated_at)
                    VALUES(?,?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            statement.setLong(3, roleId);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("User insert did not return an id");
        }
        return key.longValue();
    }

    public Optional<RegistrationStudent> lockStudentForRegistration(String studentNo) {
        List<RegistrationStudent> rows = jdbc.query("""
                SELECT student_id,user_id,status,registration_token_hash,
                       registration_token_expires_at
                  FROM student WHERE student_no=? FOR UPDATE
                """, (rs, rowNum) -> new RegistrationStudent(
                rs.getLong("student_id"),
                nullableLong(rs.getObject("user_id")),
                rs.getString("status"),
                rs.getString("registration_token_hash"),
                rs.getObject("registration_token_expires_at", LocalDateTime.class)
        ), studentNo);
        return rows.stream().findFirst();
    }

    public void bindStudent(long studentId, long userId) {
        jdbc.update("""
                UPDATE student
                   SET user_id=?,registration_token_hash=NULL,registration_token_expires_at=NULL,
                       updated_at=CURRENT_TIMESTAMP
                 WHERE student_id=? AND user_id IS NULL
                """, userId, studentId);
    }

    public Optional<UnboundTeacher> lockTeacherForAccount(long teacherId) {
        List<UnboundTeacher> rows = jdbc.query("""
                SELECT teacher_id,user_id,status FROM teacher WHERE teacher_id=? FOR UPDATE
                """, (rs, rowNum) -> new UnboundTeacher(
                rs.getLong("teacher_id"),
                nullableLong(rs.getObject("user_id")),
                rs.getString("status")
        ), teacherId);
        return rows.stream().findFirst();
    }

    public void bindTeacher(long teacherId, long userId) {
        jdbc.update("""
                UPDATE teacher SET user_id=?,updated_at=CURRENT_TIMESTAMP
                 WHERE teacher_id=? AND user_id IS NULL
                """, userId, teacherId);
    }

    public Optional<StudentTokenTarget> lockStudentTokenTarget(long studentId) {
        List<StudentTokenTarget> rows = jdbc.query("""
                SELECT student_id,user_id,status FROM student WHERE student_id=? FOR UPDATE
                """, (rs, rowNum) -> new StudentTokenTarget(
                rs.getLong("student_id"),
                nullableLong(rs.getObject("user_id")),
                rs.getString("status")
        ), studentId);
        return rows.stream().findFirst();
    }

    public void saveRegistrationToken(long studentId, String hash, LocalDateTime issuedAt, LocalDateTime expiresAt) {
        jdbc.update("""
                UPDATE student
                   SET registration_token_hash=?,registration_token_issued_at=?,
                       registration_token_expires_at=?,updated_at=CURRENT_TIMESTAMP
                 WHERE student_id=? AND user_id IS NULL
                """, hash, issuedAt, expiresAt, studentId);
    }

    public record RegistrationStudent(
            long studentId,
            Long userId,
            String status,
            String tokenHash,
            LocalDateTime tokenExpiresAt
    ) {
    }

    public record UnboundTeacher(long teacherId, Long userId, String status) {
    }

    public record StudentTokenTarget(long studentId, Long userId, String status) {
    }
}
