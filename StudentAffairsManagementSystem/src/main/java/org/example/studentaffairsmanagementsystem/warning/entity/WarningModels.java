package org.example.studentaffairsmanagementsystem.warning.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class WarningModels {
    private WarningModels() {
    }

    public record Rule(
            long ruleId,
            String ruleCode,
            String ruleName,
            String warningType,
            String scopeType,
            Long courseId,
            String courseCode,
            String courseName,
            BigDecimal thresholdValue,
            int ruleVersion,
            String severity,
            boolean enabled,
            LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo
    ) {
    }

    public record WarningRow(
            long warningId,
            long enrollmentId,
            long ruleId,
            String ruleCode,
            String ruleName,
            String warningType,
            long studentId,
            String studentNo,
            String studentName,
            long offeringId,
            String courseCode,
            String courseName,
            String termName,
            BigDecimal thresholdSnapshot,
            BigDecimal actualValue,
            String reasonSnapshot,
            String severity,
            String triggerStatus,
            String handlingStatus,
            LocalDateTime triggeredAt,
            LocalDateTime lastMatchedAt,
            LocalDateTime resolvedAt,
            Long handledByUserId,
            LocalDateTime handledAt
    ) {
    }

    public record WarningLock(
            long warningId,
            long teacherId,
            long studentId,
            String triggerStatus
    ) {
    }

    public record RefreshResult(
            Long scopeTermId,
            LocalDateTime startedAt,
            LocalDateTime completedAt,
            LocalDateTime evaluationTime,
            int hitTotal,
            int insertedCount,
            int updatedCount,
            int reactivatedCount,
            int resolvedCount,
            int unchangedCount
    ) {
    }
}
