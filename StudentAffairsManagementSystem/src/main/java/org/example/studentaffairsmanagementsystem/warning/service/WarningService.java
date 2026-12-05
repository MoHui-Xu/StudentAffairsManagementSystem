package org.example.studentaffairsmanagementsystem.warning.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.example.studentaffairsmanagementsystem.warning.entity.WarningModels;
import org.example.studentaffairsmanagementsystem.warning.repository.WarningRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class WarningService {
    private static final Set<String> TYPES = Set.of("GRADE_BELOW", "ABSENCE_COUNT");
    private static final Set<String> SCOPES = Set.of("GLOBAL", "COURSE");
    private static final Set<String> SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH");
    private static final Set<String> HANDLING = Set.of("OPEN", "IN_PROGRESS", "PROCESSED");

    private final WarningRepository repository;

    public WarningService(WarningRepository repository) {
        this.repository = repository;
    }

    public List<WarningModels.Rule> rules(CurrentActor actor) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("仅管理员可维护预警规则");
        }
        return repository.findRules();
    }

    @Transactional
    public long createRule(CurrentActor actor, RuleCommand command) {
        requireAdmin(actor);
        validateRule(
                command.type(), command.scope(), command.courseId(), command.threshold(),
                command.effectiveFrom(), command.effectiveTo()
        );
        return repository.insertRule(
                ValidationSupport.code(command.code(), "规则编码"),
                ValidationSupport.requiredText(command.name(), "规则名称"),
                ValidationSupport.status(command.type(), TYPES, "预警类型"),
                ValidationSupport.status(command.scope(), SCOPES, "适用范围"),
                command.courseId(),
                command.threshold(),
                ValidationSupport.status(
                        command.severity() == null ? "MEDIUM" : command.severity(),
                        SEVERITIES,
                        "预警等级"
                ),
                command.enabled() == null || command.enabled(),
                command.effectiveFrom(),
                command.effectiveTo()
        );
    }

    @Transactional
    public void updateRule(CurrentActor actor, long ruleId, RuleUpdate command) {
        requireAdmin(actor);
        repository.acquireWarningLock();
        boolean releaseRegistered = false;
        try {
            WarningModels.Rule existing = repository.lockRule(ruleId)
                    .orElseThrow(() -> BusinessException.notFound("预警规则不存在"));
            validateRule(
                    existing.warningType(), existing.scopeType(), existing.courseId(),
                    command.threshold(), command.effectiveFrom(), command.effectiveTo()
            );
            repository.updateRule(
                    ruleId,
                    ValidationSupport.requiredText(command.name(), "规则名称"),
                    command.threshold(),
                    ValidationSupport.status(command.severity(), SEVERITIES, "预警等级"),
                    command.enabled(),
                    command.effectiveFrom(),
                    command.effectiveTo(),
                    existing.ruleVersion() + 1
            );
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            repository.releaseWarningLock();
                        }
                    }
            );
            releaseRegistered = true;
        } finally {
            if (!releaseRegistered) {
                repository.releaseWarningLock();
            }
        }
    }

    public WarningModels.RefreshResult refresh(CurrentActor actor, Long termId) {
        requireAdmin(actor);
        return repository.refreshWarnings(termId);
    }

    public List<WarningModels.WarningRow> warnings(CurrentActor actor) {
        if (actor.isAdmin()) {
            return repository.findWarnings(null, null);
        }
        if (actor.isTeacher()) {
            return repository.findWarnings(actor.teacherId(), null);
        }
        if (actor.isStudent()) {
            return repository.findWarnings(null, actor.studentId());
        }
        throw BusinessException.forbidden("当前角色无权查看预警");
    }

    @Transactional
    public void handle(CurrentActor actor, long warningId, String status) {
        WarningModels.WarningLock warning = repository.lockWarning(warningId)
                .orElseThrow(() -> BusinessException.notFound("预警记录不存在"));
        if (actor.isTeacher() && actor.teacherId() != warning.teacherId()) {
            throw BusinessException.forbidden("只能处理本人开课预警");
        }
        if (actor.isStudent()) {
            throw BusinessException.forbidden("学生不能修改预警处理状态");
        }
        if (!"ACTIVE".equals(warning.triggerStatus())) {
            throw BusinessException.conflict("BUSINESS_CONFLICT", "已解除预警不能更新处理状态");
        }
        repository.updateHandling(
                warningId,
                ValidationSupport.status(status, HANDLING, "处理状态"),
                actor.userId()
        );
    }

    private void validateRule(
            String type, String scope, Long courseId, BigDecimal threshold,
            LocalDateTime from, LocalDateTime to
    ) {
        String normalizedType = ValidationSupport.status(type, TYPES, "预警类型");
        String normalizedScope = ValidationSupport.status(scope, SCOPES, "适用范围");
        if (threshold == null) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "阈值不能为空");
        }
        if ("GRADE_BELOW".equals(normalizedType)
                && (threshold.compareTo(BigDecimal.ZERO) < 0
                || threshold.compareTo(new BigDecimal("100")) > 0)) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "成绩阈值必须在 0 至 100 之间");
        }
        if ("ABSENCE_COUNT".equals(normalizedType)
                && (threshold.compareTo(BigDecimal.ONE) < 0
                || threshold.stripTrailingZeros().scale() > 0)) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "缺勤阈值必须为正整数");
        }
        if ("GLOBAL".equals(normalizedScope) && courseId != null) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "全局规则不能绑定课程");
        }
        if ("COURSE".equals(normalizedScope) && courseId == null) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "课程规则必须指定课程");
        }
        if (from == null || (to != null && !to.isAfter(from))) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "规则有效期必须有效");
        }
    }

    private void requireAdmin(CurrentActor actor) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("仅管理员可执行该操作");
        }
    }

    public record RuleCommand(
            String code,
            String name,
            String type,
            String scope,
            Long courseId,
            BigDecimal threshold,
            String severity,
            Boolean enabled,
            LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo
    ) {
    }

    public record RuleUpdate(
            String name,
            BigDecimal threshold,
            String severity,
            boolean enabled,
            LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo
    ) {
    }
}
