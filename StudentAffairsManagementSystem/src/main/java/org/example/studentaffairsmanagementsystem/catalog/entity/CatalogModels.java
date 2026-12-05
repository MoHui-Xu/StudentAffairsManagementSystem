package org.example.studentaffairsmanagementsystem.catalog.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class CatalogModels {
    private CatalogModels() {
    }

    public record Course(
            long courseId,
            String courseCode,
            String courseName,
            BigDecimal credit,
            String status
    ) {
    }

    public record AcademicTerm(
            long termId,
            String termCode,
            String termName,
            LocalDate startDate,
            LocalDate endDate,
            String status
    ) {
    }
}
