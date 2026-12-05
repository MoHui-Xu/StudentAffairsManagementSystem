package org.example.studentaffairsmanagementsystem.grade.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class GradeModels {
    private GradeModels() {
    }

    public record GradeRow(
            Long gradeId,
            long enrollmentId,
            long studentId,
            String studentNo,
            String studentName,
            long offeringId,
            String offeringCode,
            String courseCode,
            String courseName,
            String termName,
            BigDecimal usualScore,
            BigDecimal examScore,
            BigDecimal finalScore,
            String publicationStatus,
            LocalDateTime publishedAt
    ) {
    }
}
