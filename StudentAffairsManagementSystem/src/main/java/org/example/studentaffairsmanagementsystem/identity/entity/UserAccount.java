package org.example.studentaffairsmanagementsystem.identity.entity;

public record UserAccount(
        long userId,
        String username,
        String passwordHash,
        String roleCode,
        String status,
        Long studentId,
        Long teacherId
) {
}
