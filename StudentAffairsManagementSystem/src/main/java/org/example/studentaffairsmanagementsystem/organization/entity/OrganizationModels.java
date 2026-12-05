package org.example.studentaffairsmanagementsystem.organization.entity;

import java.time.LocalDateTime;

public final class OrganizationModels {
    private OrganizationModels() {
    }

    public record College(
            long collegeId,
            String collegeCode,
            String collegeName,
            String status
    ) {
    }

    public record Major(
            long majorId,
            long collegeId,
            String collegeCode,
            String collegeName,
            String majorCode,
            String majorName,
            String status
    ) {
    }

    public record ClassGroup(
            long classId,
            long majorId,
            long collegeId,
            String majorCode,
            String majorName,
            String classCode,
            String className,
            int entryYear,
            String status
    ) {
    }

    public record Student(
            long studentId,
            String studentNo,
            Long userId,
            long classId,
            String classCode,
            String className,
            String majorName,
            String collegeName,
            String studentName,
            String gender,
            String status,
            LocalDateTime registrationTokenExpiresAt
    ) {
    }

    public record Teacher(
            long teacherId,
            String teacherNo,
            Long userId,
            Long collegeId,
            String collegeName,
            String teacherName,
            String title,
            String status
    ) {
    }
}
