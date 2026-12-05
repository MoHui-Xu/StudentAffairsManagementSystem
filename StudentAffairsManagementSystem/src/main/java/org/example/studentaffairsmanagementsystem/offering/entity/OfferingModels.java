package org.example.studentaffairsmanagementsystem.offering.entity;

import java.time.LocalDateTime;

public final class OfferingModels {
    private OfferingModels() {
    }

    public record Offering(
            long offeringId,
            String offeringCode,
            long courseId,
            String courseCode,
            String courseName,
            long termId,
            String termCode,
            String termName,
            long teacherId,
            String teacherNo,
            String teacherName,
            Long targetClassId,
            String targetClassCode,
            String targetClassName,
            int capacity,
            long activeCount,
            long seatsLeft,
            String status,
            LocalDateTime enrollOpenAt,
            LocalDateTime enrollCloseAt,
            LocalDateTime dropDeadline
    ) {
    }

    public record RosterMember(
            long enrollmentId,
            long studentId,
            String studentNo,
            String studentName,
            String classCode,
            String className,
            String enrollmentStatus,
            LocalDateTime enrolledAt
    ) {
    }

    public record OfferingLock(
            long offeringId,
            long courseId,
            String courseStatus,
            long termId,
            String termStatus,
            long teacherId,
            String teacherStatus,
            Long targetClassId,
            String targetClassStatus,
            int capacity,
            String status,
            LocalDateTime enrollOpenAt,
            LocalDateTime enrollCloseAt,
            LocalDateTime dropDeadline
    ) {
    }

    public record EnrollmentLock(
            long enrollmentId,
            long studentId,
            long offeringId,
            String status
    ) {
    }

    public record EnrollmentContext(
            long enrollmentId,
            long studentId,
            long offeringId,
            long teacherId,
            String enrollmentStatus,
            String studentStatus
    ) {
    }

    public record OpenOffering(
            long offeringId,
            String offeringCode,
            String courseCode,
            String courseName,
            String termName,
            int capacity,
            long activeCount,
            long seatsLeft,
            LocalDateTime enrollOpenAt,
            LocalDateTime enrollCloseAt,
            LocalDateTime dropDeadline
    ) {
    }

    public record StudentEligibility(long studentId, long classId, String studentStatus) {
    }
}
