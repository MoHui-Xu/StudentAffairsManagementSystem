package org.example.studentaffairsmanagementsystem.organization.repository;

import org.example.studentaffairsmanagementsystem.organization.entity.OrganizationModels;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class OrganizationRepository {
    private final JdbcTemplate jdbc;

    public OrganizationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<OrganizationModels.College> COLLEGE_MAPPER = (rs, i) ->
            new OrganizationModels.College(
                    rs.getLong("college_id"),
                    rs.getString("college_code"),
                    rs.getString("college_name"),
                    rs.getString("status")
            );

    private static final RowMapper<OrganizationModels.Major> MAJOR_MAPPER = (rs, i) ->
            new OrganizationModels.Major(
                    rs.getLong("major_id"),
                    rs.getLong("college_id"),
                    rs.getString("college_code"),
                    rs.getString("college_name"),
                    rs.getString("major_code"),
                    rs.getString("major_name"),
                    rs.getString("status")
            );

    private static final RowMapper<OrganizationModels.ClassGroup> CLASS_MAPPER = (rs, i) ->
            new OrganizationModels.ClassGroup(
                    rs.getLong("class_id"),
                    rs.getLong("major_id"),
                    rs.getLong("college_id"),
                    rs.getString("major_code"),
                    rs.getString("major_name"),
                    rs.getString("class_code"),
                    rs.getString("class_name"),
                    rs.getInt("entry_year"),
                    rs.getString("status")
            );

    private static final RowMapper<OrganizationModels.Student> STUDENT_MAPPER = (rs, i) ->
            new OrganizationModels.Student(
                    rs.getLong("student_id"),
                    rs.getString("student_no"),
                    nullableLong(rs.getObject("user_id")),
                    rs.getLong("class_id"),
                    rs.getString("class_code"),
                    rs.getString("class_name"),
                    rs.getString("major_name"),
                    rs.getString("college_name"),
                    rs.getString("student_name"),
                    rs.getString("gender"),
                    rs.getString("status"),
                    rs.getObject("registration_token_expires_at", LocalDateTime.class)
            );

    private static final RowMapper<OrganizationModels.Teacher> TEACHER_MAPPER = (rs, i) ->
            new OrganizationModels.Teacher(
                    rs.getLong("teacher_id"),
                    rs.getString("teacher_no"),
                    nullableLong(rs.getObject("user_id")),
                    nullableLong(rs.getObject("college_id")),
                    rs.getString("college_name"),
                    rs.getString("teacher_name"),
                    rs.getString("title"),
                    rs.getString("status")
            );

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    public List<OrganizationModels.College> findColleges() {
        return jdbc.query("""
                SELECT college_id,college_code,college_name,status
                  FROM college ORDER BY college_code
                """, COLLEGE_MAPPER);
    }

    public long insertCollege(String code, String name) {
        return insert("""
                INSERT INTO college(college_code,college_name,status,created_at,updated_at)
                VALUES(?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """, code, name);
    }

    public void updateCollege(long id, String name, String status) {
        jdbc.update("""
                UPDATE college SET college_name=?,status=?,updated_at=CURRENT_TIMESTAMP
                 WHERE college_id=?
                """, name, status, id);
    }

    public List<OrganizationModels.Major> findMajors(Long collegeId) {
        StringBuilder sql = new StringBuilder("""
                SELECT m.major_id,m.college_id,c.college_code,c.college_name,
                       m.major_code,m.major_name,m.status
                  FROM major m JOIN college c ON c.college_id=m.college_id
                 WHERE 1=1
                """);
        List<Object> args = new ArrayList<>();
        if (collegeId != null) {
            sql.append(" AND m.college_id=?");
            args.add(collegeId);
        }
        sql.append(" ORDER BY c.college_code,m.major_code");
        return jdbc.query(sql.toString(), MAJOR_MAPPER, args.toArray());
    }

    public long insertMajor(long collegeId, String code, String name) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO major(college_id,major_code,major_name,status,created_at,updated_at)
                    VALUES(?,?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, collegeId);
            statement.setString(2, code);
            statement.setString(3, name);
            return statement;
        }, holder);
        return key(holder);
    }

    public void updateMajor(long id, String name, String status) {
        jdbc.update("""
                UPDATE major SET major_name=?,status=?,updated_at=CURRENT_TIMESTAMP
                 WHERE major_id=?
                """, name, status, id);
    }

    public List<OrganizationModels.ClassGroup> findClasses(Long majorId) {
        StringBuilder sql = new StringBuilder("""
                SELECT cg.class_id,cg.major_id,m.college_id,m.major_code,m.major_name,
                       cg.class_code,cg.class_name,cg.entry_year,cg.status
                  FROM class_group cg JOIN major m ON m.major_id=cg.major_id
                 WHERE 1=1
                """);
        List<Object> args = new ArrayList<>();
        if (majorId != null) {
            sql.append(" AND cg.major_id=?");
            args.add(majorId);
        }
        sql.append(" ORDER BY m.major_code,cg.entry_year,cg.class_code");
        return jdbc.query(sql.toString(), CLASS_MAPPER, args.toArray());
    }

    public long insertClass(long majorId, String code, String name, int entryYear) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO class_group(major_id,class_code,class_name,entry_year,status,created_at,updated_at)
                    VALUES(?,?,?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, majorId);
            statement.setString(2, code);
            statement.setString(3, name);
            statement.setInt(4, entryYear);
            return statement;
        }, holder);
        return key(holder);
    }

    public void updateClass(long id, String name, String status) {
        jdbc.update("""
                UPDATE class_group SET class_name=?,status=?,updated_at=CURRENT_TIMESTAMP
                 WHERE class_id=?
                """, name, status, id);
    }

    public List<OrganizationModels.Student> findStudents(Long classId) {
        StringBuilder sql = new StringBuilder("""
                SELECT s.student_id,s.student_no,s.user_id,s.class_id,
                       cg.class_code,cg.class_name,m.major_name,c.college_name,
                       s.student_name,s.gender,s.status,s.registration_token_expires_at
                  FROM student s
                  JOIN class_group cg ON cg.class_id=s.class_id
                  JOIN major m ON m.major_id=cg.major_id
                  JOIN college c ON c.college_id=m.college_id
                 WHERE 1=1
                """);
        List<Object> args = new ArrayList<>();
        if (classId != null) {
            sql.append(" AND s.class_id=?");
            args.add(classId);
        }
        sql.append(" ORDER BY s.student_no");
        return jdbc.query(sql.toString(), STUDENT_MAPPER, args.toArray());
    }

    public Optional<OrganizationModels.Student> findStudentByUser(long userId) {
        List<OrganizationModels.Student> rows = jdbc.query("""
                SELECT s.student_id,s.student_no,s.user_id,s.class_id,
                       cg.class_code,cg.class_name,m.major_name,c.college_name,
                       s.student_name,s.gender,s.status,s.registration_token_expires_at
                  FROM student s
                  JOIN class_group cg ON cg.class_id=s.class_id
                  JOIN major m ON m.major_id=cg.major_id
                  JOIN college c ON c.college_id=m.college_id
                 WHERE s.user_id=?
                """, STUDENT_MAPPER, userId);
        return rows.stream().findFirst();
    }

    public long insertStudent(long classId, String studentNo, String name, String gender) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO student(student_no,user_id,class_id,student_name,gender,status,created_at,updated_at)
                    VALUES(?,NULL,?,?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, studentNo);
            statement.setLong(2, classId);
            statement.setString(3, name);
            statement.setString(4, gender);
            return statement;
        }, holder);
        return key(holder);
    }

    public void updateStudent(long id, String name, String gender, String status) {
        jdbc.update("""
                UPDATE student SET student_name=?,gender=?,status=?,updated_at=CURRENT_TIMESTAMP
                 WHERE student_id=?
                """, name, gender, status, id);
    }

    public List<OrganizationModels.Teacher> findTeachers(Long collegeId) {
        StringBuilder sql = new StringBuilder("""
                SELECT t.teacher_id,t.teacher_no,t.user_id,t.college_id,c.college_name,
                       t.teacher_name,t.title,t.status
                  FROM teacher t LEFT JOIN college c ON c.college_id=t.college_id
                 WHERE 1=1
                """);
        List<Object> args = new ArrayList<>();
        if (collegeId != null) {
            sql.append(" AND t.college_id=?");
            args.add(collegeId);
        }
        sql.append(" ORDER BY t.teacher_no");
        return jdbc.query(sql.toString(), TEACHER_MAPPER, args.toArray());
    }

    public Optional<OrganizationModels.Teacher> findTeacherByUser(long userId) {
        List<OrganizationModels.Teacher> rows = jdbc.query("""
                SELECT t.teacher_id,t.teacher_no,t.user_id,t.college_id,c.college_name,
                       t.teacher_name,t.title,t.status
                  FROM teacher t LEFT JOIN college c ON c.college_id=t.college_id
                 WHERE t.user_id=?
                """, TEACHER_MAPPER, userId);
        return rows.stream().findFirst();
    }

    public long insertTeacher(Long collegeId, String teacherNo, String name, String title) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO teacher(teacher_no,user_id,college_id,teacher_name,title,status,created_at,updated_at)
                    VALUES(?,?,?,?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, teacherNo);
            statement.setNull(2, java.sql.Types.BIGINT);
            if (collegeId == null) {
                statement.setNull(3, java.sql.Types.BIGINT);
            } else {
                statement.setLong(3, collegeId);
            }
            statement.setString(4, name);
            statement.setString(5, title);
            return statement;
        }, holder);
        return key(holder);
    }

    public void updateTeacher(long id, String name, String title, String status) {
        jdbc.update("""
                UPDATE teacher SET teacher_name=?,title=?,status=?,updated_at=CURRENT_TIMESTAMP
                 WHERE teacher_id=?
                """, name, title, status, id);
    }

    public boolean activeExists(String table, String idColumn, long id) {
        if (!List.of("college", "major", "class_group").contains(table)) {
            throw new IllegalArgumentException("Unsupported lookup");
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + idColumn + "=? AND status='ACTIVE'",
                Integer.class,
                id
        );
        return count != null && count > 0;
    }

    private long insert(String sql, Object... args) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            return statement;
        }, holder);
        return key(holder);
    }

    private long key(KeyHolder holder) {
        Number key = holder.getKey();
        if (key == null) {
            throw new IllegalStateException("Insert did not return an id");
        }
        return key.longValue();
    }
}
