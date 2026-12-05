package org.example.studentaffairsmanagementsystem.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final Pattern DATABASE_SIGNAL = Pattern.compile("\\b(E_[A-Z0-9_]+)\\b");

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> business(BusinessException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(ApiError.of(exception.getCode(), exception.getMessage(), null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            fields.put(error.getField(), error.getDefaultMessage());
        }
        return ResponseEntity.badRequest()
                .body(ApiError.of("VALIDATION_ERROR", "请求参数校验失败", fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest()
                .body(ApiError.of("VALIDATION_ERROR", "请求体格式错误", null));
    }

    @ExceptionHandler({CannotAcquireLockException.class, DeadlockLoserDataAccessException.class})
    public ResponseEntity<ApiError> retryableLock(DataAccessException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of("CONCURRENT_CONFLICT", "并发操作冲突，请稍后重试", null));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> integrity(DataIntegrityViolationException exception) {
        String message = mostSpecificMessage(exception);
        LOGGER.warn("Database integrity violation, sqlState={}", sqlState(exception));
        Matcher matcher = DATABASE_SIGNAL.matcher(message);
        if (matcher.find()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of(matcher.group(1), databaseMessage(matcher.group(1)), null));
        }
        if (message.contains("Duplicate entry")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_RESOURCE", "业务代码或唯一关系已经存在", null));
        }
        if (message.contains("foreign key constraint")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("REFERENCE_CONFLICT", "引用的业务对象不存在或仍被使用", null));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of("BUSINESS_CONFLICT", "数据库完整性约束拒绝该操作", null));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiError> dataAccess(DataAccessException exception) {
        String message = mostSpecificMessage(exception);
        LOGGER.warn("Database access failure, sqlState={}", sqlState(exception));
        Matcher matcher = DATABASE_SIGNAL.matcher(message);
        if (matcher.find()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of(matcher.group(1), databaseMessage(matcher.group(1)), null));
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiError.of("DATABASE_ERROR", "数据库操作失败", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception exception) {
        LOGGER.error("Unexpected API failure", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiError.of("INTERNAL_ERROR", "服务器处理请求失败", null));
    }

    private String mostSpecificMessage(DataAccessException exception) {
        return exception.getMostSpecificCause().getMessage() == null
                ? exception.getMessage()
                : exception.getMostSpecificCause().getMessage();
    }

    private String sqlState(DataAccessException exception) {
        Throwable cause = exception.getMostSpecificCause();
        if (cause instanceof java.sql.SQLException database) {
            return database.getSQLState();
        }
        return "unknown";
    }

    private String databaseMessage(String code) {
        return switch (code) {
            case "E_DROP_HAS_GRADE" -> "该选课已有成绩，不能普通退课";
            case "E_DROP_HAS_ATTENDANCE" -> "该选课已有已登记或已完成考勤，不能普通退课";
            case "E_CAPACITY_BELOW_ENROLLED" -> "容量不能低于当前有效选课人数";
            case "E_OFFERING_STATUS_TRANSITION" -> "不允许该开课状态转换";
            case "E_SESSION_ROSTER_INCOMPLETE" -> "考勤名册尚未全部登记";
            case "E_SESSION_EMPTY_ROSTER" -> "没有有效选课学生，不能创建考勤课次";
            case "E_SESSION_OFFERING_OR_DATE" -> "考勤课次不属于有效学期日期或开课已取消";
            case "E_ATTENDANCE_ENROLLMENT_MISMATCH" -> "考勤名单与开课不一致";
            case "E_ATTENDANCE_CANCELLED_IMMUTABLE" -> "已取消课次不能修改考勤";
            case "E_GRADE_ENROLLMENT_NOT_ACTIVE" -> "只有有效选课可以录入或发布成绩";
            case "E_WARNING_RULE_VERSION_REQUIRED" -> "规则定义变更时必须递增版本";
            case "E_WARNING_REFRESH_LOCK_TIMEOUT" -> "预警刷新正在执行，请稍后重试";
            default -> "数据库业务约束拒绝该操作";
        };
    }
}
