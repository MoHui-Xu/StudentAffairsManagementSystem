package org.example.studentaffairsmanagementsystem.attendance.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class AttendanceModels {
    private AttendanceModels() {
    }

    public record SessionSummary(
            long sessionId,
            long offeringId,
            String offeringCode,
            String courseCode,
            String courseName,
            LocalDate sessionDate,
            int sessionNo,
            String status,
            long expectedCount,
            long registeredCount,
            LocalDateTime createdAt,
            LocalDateTime completedAt,
            LocalDateTime cancelledAt
    ) {
    }

    public record AttendanceRow(
            long attendanceId,
            long sessionId,
            long enrollmentId,
            long studentId,
            String studentNo,
            String studentName,
            String attendanceStatus,
            String remark,
            Long recordedByUserId,
            LocalDateTime recordedAt
    ) {
    }

    public record SessionLock(
            long sessionId,
            long offeringId,
            long teacherId,
            LocalDate sessionDate,
            int sessionNo,
            String status,
            LocalDate termStartDate,
            LocalDate termEndDate,
            String offeringStatus
    ) {
    }

    public record RecordLock(
            long attendanceId,
            long sessionId,
            long enrollmentId,
            long offeringId,
            long teacherId,
            String sessionStatus,
            String attendanceStatus
    ) {
    }
}
