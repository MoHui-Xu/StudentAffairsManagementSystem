package org.example.studentaffairsmanagementsystem.common;

import java.io.Serializable;

public record CurrentActor(
        long userId,
        String username,
        Role role,
        Long studentId,
        Long teacherId
) implements Serializable {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isTeacher() {
        return role == Role.TEACHER;
    }

    public boolean isStudent() {
        return role == Role.STUDENT;
    }
}
