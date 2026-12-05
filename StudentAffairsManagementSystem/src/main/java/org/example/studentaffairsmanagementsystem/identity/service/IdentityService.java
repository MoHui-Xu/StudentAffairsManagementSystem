package org.example.studentaffairsmanagementsystem.identity.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.example.studentaffairsmanagementsystem.identity.entity.UserAccount;
import org.example.studentaffairsmanagementsystem.identity.repository.IdentityRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;

@Service
public class IdentityService {
    private final IdentityRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public IdentityService(IdentityRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    public CurrentActor login(String username, String password) {
        String normalized = normalizeUsername(username);
        UserAccount user = repository.findUserByUsername(normalized)
                .orElseThrow(() -> BusinessException.badRequest(
                        "INVALID_CREDENTIALS", "用户名或密码错误"));
        if (!"ACTIVE".equals(user.status()) || !passwordEncoder.matches(password, user.passwordHash())) {
            throw BusinessException.badRequest("INVALID_CREDENTIALS", "用户名或密码错误");
        }

        Role role;
        try {
            role = Role.valueOf(user.roleCode());
        } catch (IllegalArgumentException exception) {
            throw BusinessException.forbidden("账号角色配置无效");
        }
        if (role == Role.STUDENT) {
            requireActiveProfile(user.studentId(), "STUDENT");
        } else if (role == Role.TEACHER) {
            requireActiveProfile(user.teacherId(), "TEACHER");
        } else if (user.studentId() != null || user.teacherId() != null) {
            throw BusinessException.forbidden("管理员账号身份配置无效");
        }
        return new CurrentActor(
                user.userId(), user.username(), role, user.studentId(), user.teacherId()
        );
    }

    public CurrentActor refreshActor(CurrentActor actor) {
        UserAccount user = repository.findUserById(actor.userId())
                .orElseThrow(BusinessException::unauthorized);
        if (!"ACTIVE".equals(user.status())) {
            throw BusinessException.unauthorized();
        }
        Role currentRole = Role.valueOf(user.roleCode());
        if (currentRole != actor.role()) {
            throw BusinessException.unauthorized();
        }
        return new CurrentActor(user.userId(), user.username(), currentRole, user.studentId(), user.teacherId());
    }

    @Transactional
    public long registerStudent(String studentNo, String registrationToken, String username, String password) {
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "密码长度必须为 8 至 72 个字符");
        }
        IdentityRepository.RegistrationStudent student = repository
                .lockStudentForRegistration(ValidationSupport.requiredText(studentNo, "学号"))
                .orElseThrow(() -> BusinessException.notFound("学生资料不存在"));
        String normalizedUsername = normalizeUsername(username);
        if (student.userId() != null) {
            throw BusinessException.conflict("REGISTRATION_CREDENTIAL_INVALID", "学生已绑定账号");
        }
        if (!"ACTIVE".equals(student.status())) {
            throw BusinessException.conflict("REGISTRATION_CREDENTIAL_INVALID", "学生资料不可用");
        }
        if (student.tokenHash() == null || student.tokenExpiresAt() == null
                || !student.tokenExpiresAt().isAfter(ValidationSupport.businessNow())) {
            throw BusinessException.conflict("REGISTRATION_CREDENTIAL_INVALID", "注册凭据无效或已过期");
        }
        if (!constantTimeEquals(student.tokenHash(), sha256Hex(registrationToken))) {
            throw BusinessException.conflict("REGISTRATION_CREDENTIAL_INVALID", "注册凭据无效或已过期");
        }
        if (repository.usernameExists(normalizedUsername)) {
            throw BusinessException.conflict("DUPLICATE_USERNAME", "用户名已存在");
        }
        long userId = repository.insertUser(
                normalizedUsername,
                passwordEncoder.encode(password),
                Role.STUDENT.name()
        );
        repository.bindStudent(student.studentId(), userId);
        return userId;
    }

    @Transactional
    public long createTeacherAccount(long teacherId, String username, String password) {
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "密码长度必须为 8 至 72 个字符");
        }
        IdentityRepository.UnboundTeacher teacher = repository.lockTeacherForAccount(teacherId)
                .orElseThrow(() -> BusinessException.notFound("教师资料不存在"));
        if (teacher.userId() != null) {
            throw BusinessException.conflict("IDENTITY_ALREADY_BOUND", "教师资料已绑定账号");
        }
        if (!"ACTIVE".equals(teacher.status())) {
            throw BusinessException.conflict("PROFILE_INACTIVE", "教师资料未启用");
        }
        String normalizedUsername = normalizeUsername(username);
        if (repository.usernameExists(normalizedUsername)) {
            throw BusinessException.conflict("DUPLICATE_USERNAME", "用户名已存在");
        }
        long userId = repository.insertUser(
                normalizedUsername,
                passwordEncoder.encode(password),
                Role.TEACHER.name()
        );
        repository.bindTeacher(teacherId, userId);
        return userId;
    }

    @Transactional
    public IssuedRegistrationCredential issueStudentCredential(long studentId) {
        IdentityRepository.StudentTokenTarget student = repository.lockStudentTokenTarget(studentId)
                .orElseThrow(() -> BusinessException.notFound("学生资料不存在"));
        if (student.userId() != null) {
            throw BusinessException.conflict("IDENTITY_ALREADY_BOUND", "学生已绑定账号");
        }
        if (!"ACTIVE".equals(student.status())) {
            throw BusinessException.conflict("PROFILE_INACTIVE", "学生资料未启用");
        }
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        LocalDateTime issuedAt = ValidationSupport.businessNow();
        LocalDateTime expiresAt = issuedAt.plusHours(24);
        repository.saveRegistrationToken(student.studentId(), sha256Hex(token), issuedAt, expiresAt);
        return new IssuedRegistrationCredential(token, expiresAt);
    }

    private void requireActiveProfile(Long profileId, String type) {
        if (profileId == null || !repository.profileActive(type, profileId)) {
            throw BusinessException.forbidden("账号未绑定有效业务资料");
        }
    }

    private String normalizeUsername(String username) {
        return ValidationSupport.requiredText(username, "用户名").toLowerCase(Locale.ROOT);
    }

    private String sha256Hex(String value) {
        String checked = ValidationSupport.requiredText(value, "注册凭据");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(checked.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                result.append(String.format("%02x", item));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.US_ASCII),
                right.getBytes(StandardCharsets.US_ASCII)
        );
    }

    public record IssuedRegistrationCredential(String token, LocalDateTime expiresAt) {
    }
}
