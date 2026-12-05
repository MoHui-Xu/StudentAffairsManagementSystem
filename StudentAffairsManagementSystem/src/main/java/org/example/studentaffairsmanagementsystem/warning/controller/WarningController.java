package org.example.studentaffairsmanagementsystem.warning.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.example.studentaffairsmanagementsystem.warning.entity.WarningModels;
import org.example.studentaffairsmanagementsystem.warning.service.WarningService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class WarningController {
    private final WarningService service;
    private final SessionAuthentication authentication;

    public WarningController(WarningService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @GetMapping("/warning-rules")
    public List<WarningModels.Rule> rules(HttpServletRequest request) {
        return service.rules(authentication.requireRole(request, Role.ADMIN));
    }

    @PostMapping("/warning-rules")
    public ResponseEntity<Map<String, Object>> createRule(
            @Valid @RequestBody RuleRequest body,
            HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(request, Role.ADMIN);
        long id = service.createRule(actor, new WarningService.RuleCommand(
                body.code(), body.name(), body.type(), body.scope(), body.courseId(),
                body.threshold(), body.severity(), body.enabled(),
                body.effectiveFrom(), body.effectiveTo()
        ));
        return ResponseEntity.created(URI.create("/api/v1/warning-rules/" + id))
                .body(Map.of("ruleId", id));
    }

    @PutMapping("/warning-rules/{id}")
    public ResponseEntity<Void> updateRule(
            @PathVariable long id,
            @Valid @RequestBody RuleUpdateRequest body,
            HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(request, Role.ADMIN);
        service.updateRule(actor, id, new WarningService.RuleUpdate(
                body.name(), body.threshold(), body.severity(), body.enabled(),
                body.effectiveFrom(), body.effectiveTo()
        ));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/warnings/refresh")
    public WarningModels.RefreshResult refresh(
            @RequestParam(required = false) Long termId,
            HttpServletRequest request
    ) {
        return service.refresh(authentication.requireRole(request, Role.ADMIN), termId);
    }

    @GetMapping("/warnings")
    public List<WarningModels.WarningRow> warnings(HttpServletRequest request) {
        return service.warnings(
                authentication.requireRole(request, Role.ADMIN, Role.TEACHER, Role.STUDENT)
        );
    }

    @PatchMapping("/warnings/{id}/status")
    public ResponseEntity<Void> handle(
            @PathVariable long id,
            @Valid @RequestBody HandlingRequest body,
            HttpServletRequest request
    ) {
        service.handle(
                authentication.requireRole(request, Role.ADMIN, Role.TEACHER),
                id, body.status()
        );
        return ResponseEntity.noContent().build();
    }

    public record RuleRequest(
            @NotBlank String code,
            @NotBlank String name,
            @NotBlank String type,
            @NotBlank String scope,
            Long courseId,
            @NotNull @DecimalMin("0") BigDecimal threshold,
            String severity,
            Boolean enabled,
            @NotNull LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo
    ) {
    }

    public record RuleUpdateRequest(
            @NotBlank String name,
            @NotNull @DecimalMin("0") BigDecimal threshold,
            @NotBlank String severity,
            boolean enabled,
            @NotNull LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo
    ) {
    }

    public record HandlingRequest(@NotBlank String status) {
    }
}
