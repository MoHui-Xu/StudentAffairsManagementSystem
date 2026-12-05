package org.example.studentaffairsmanagementsystem.common;

import java.time.LocalDateTime;

public record ApiError(
        String code,
        String message,
        Object details,
        LocalDateTime timestamp
) {
    public static ApiError of(String code, String message, Object details) {
        return new ApiError(code, message, details, LocalDateTime.now());
    }
}
