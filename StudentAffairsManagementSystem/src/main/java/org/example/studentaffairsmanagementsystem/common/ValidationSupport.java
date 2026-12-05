package org.example.studentaffairsmanagementsystem.common;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Set;

public final class ValidationSupport {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private ValidationSupport() {
    }

    public static String requiredText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw BusinessException.badRequest("VALIDATION_ERROR", field + "不能为空");
        }
        return value.trim();
    }

    public static String code(String value, String field) {
        return requiredText(value, field).toUpperCase(Locale.ROOT);
    }

    public static String status(String value, Set<String> allowed, String field) {
        String normalized = code(value, field);
        if (!allowed.contains(normalized)) {
            throw BusinessException.badRequest("VALIDATION_ERROR",
                    field + "必须为 " + String.join("/", allowed));
        }
        return normalized;
    }

    public static LocalDateTime businessNow() {
        return LocalDateTime.now(BUSINESS_ZONE).withNano(0);
    }

    public static void requireChronology(LocalDateTime open, LocalDateTime close, LocalDateTime drop) {
        try {
            if (open.isAfter(close) || close.isAfter(drop)) {
                throw BusinessException.badRequest("VALIDATION_ERROR",
                        "选课开始、截止和退课截止时间必须依次不晚于下一项");
            }
        } catch (DateTimeException exception) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "时间窗口无效");
        }
    }
}
