package org.example.studentaffairsmanagementsystem.statistics.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class StatisticsModels {
    private StatisticsModels() {
    }

    public record StudentCount(
            long collegeId,
            String collegeName,
            long majorId,
            String majorName,
            long classId,
            String className,
            long studentCount
    ) {
    }

    public record OfferingStatistics(
            long offeringId,
            String offeringCode,
            String courseCode,
            String courseName,
            long activeEnrollmentCount,
            long publishedGradeCount,
            BigDecimal averageFinalScore,
            long passedCount,
            BigDecimal passRate
    ) {
    }

    public record CoursePerformance(
            String courseCode,
            String courseName,
            long publishedCount,
            BigDecimal averageScore,
            long passedCount,
            BigDecimal passRatePercent
    ) {
    }

    public record StudentRanking(
            long offeringId,
            long studentId,
            String studentNo,
            String studentName,
            BigDecimal finalScore,
            long classRank
    ) {
    }

    public record AttendanceTrend(
            long sessionId,
            LocalDate sessionDate,
            int sessionNo,
            long presentCount,
            long lateCount,
            long leaveCount,
            long absentCount
    ) {
    }

    public record WarningSummary(
            String courseCode,
            String courseName,
            String warningType,
            String severity,
            long warningCount
    ) {
    }
}
