package org.example.studentaffairsmanagementsystem.catalog.repository;

import org.example.studentaffairsmanagementsystem.catalog.entity.CatalogModels;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

@Repository
public class CatalogRepository {
    private final JdbcTemplate jdbc;

    public CatalogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<CatalogModels.Course> COURSE_MAPPER = (rs, i) ->
            new CatalogModels.Course(
                    rs.getLong("course_id"),
                    rs.getString("course_code"),
                    rs.getString("course_name"),
                    rs.getBigDecimal("credit"),
                    rs.getString("status")
            );

    private static final RowMapper<CatalogModels.AcademicTerm> TERM_MAPPER = (rs, i) ->
            new CatalogModels.AcademicTerm(
                    rs.getLong("term_id"),
                    rs.getString("term_code"),
                    rs.getString("term_name"),
                    rs.getDate("start_date").toLocalDate(),
                    rs.getDate("end_date").toLocalDate(),
                    rs.getString("status")
            );

    public List<CatalogModels.Course> findCourses() {
        return jdbc.query("""
                SELECT course_id,course_code,course_name,credit,status
                  FROM course ORDER BY course_code
                """, COURSE_MAPPER);
    }

    public long insertCourse(String code, String name, BigDecimal credit) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO course(course_code,course_name,credit,status,created_at,updated_at)
                    VALUES(?,?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, code);
            statement.setString(2, name);
            statement.setBigDecimal(3, credit);
            return statement;
        }, holder);
        return key(holder);
    }

    public void updateCourse(long id, String name, BigDecimal credit, String status) {
        jdbc.update("""
                UPDATE course SET course_name=?,credit=?,status=?,updated_at=CURRENT_TIMESTAMP
                 WHERE course_id=?
                """, name, credit, status, id);
    }

    public List<CatalogModels.AcademicTerm> findTerms() {
        return jdbc.query("""
                SELECT term_id,term_code,term_name,start_date,end_date,status
                  FROM academic_term ORDER BY start_date DESC
                """, TERM_MAPPER);
    }

    public long insertTerm(
            String code, String name, LocalDate start, LocalDate end, String status
    ) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO academic_term(
                        term_code,term_name,start_date,end_date,status,created_at
                    ) VALUES(?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, code);
            statement.setString(2, name);
            statement.setDate(3, Date.valueOf(start));
            statement.setDate(4, Date.valueOf(end));
            statement.setString(5, status);
            return statement;
        }, holder);
        return key(holder);
    }

    public void updateTerm(
            long id, String name, LocalDate start, LocalDate end, String status
    ) {
        jdbc.update("""
                UPDATE academic_term SET term_name=?,start_date=?,end_date=?,status=?
                 WHERE term_id=?
                """, name, start, end, status, id);
    }

    private long key(KeyHolder holder) {
        Number key = holder.getKey();
        if (key == null) {
            throw new IllegalStateException("Insert did not return an id");
        }
        return key.longValue();
    }
}
