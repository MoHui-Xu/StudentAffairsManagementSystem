package org.example.studentaffairsmanagementsystem.catalog.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.example.studentaffairsmanagementsystem.catalog.entity.CatalogModels;
import org.example.studentaffairsmanagementsystem.catalog.service.CatalogService;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final CatalogService service;
    private final SessionAuthentication authentication;

    public CatalogController(CatalogService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @GetMapping("/courses")
    public List<CatalogModels.Course> courses(HttpServletRequest request) {
        authentication.require(request);
        return service.courses();
    }

    @PostMapping("/courses")
    public ResponseEntity<Map<String, Object>> createCourse(
            @Valid @RequestBody CourseRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long id = service.createCourse(body.code(), body.name(), body.credit());
        return ResponseEntity.created(URI.create("/api/v1/courses/" + id))
                .body(Map.of("courseId", id));
    }

    @PutMapping("/courses/{id}")
    public ResponseEntity<Void> updateCourse(
            @PathVariable long id,
            @Valid @RequestBody CourseUpdateRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        service.updateCourse(id, body.name(), body.credit(), body.status());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/terms")
    public List<CatalogModels.AcademicTerm> terms(HttpServletRequest request) {
        authentication.require(request);
        return service.terms();
    }

    @PostMapping("/terms")
    public ResponseEntity<Map<String, Object>> createTerm(
            @Valid @RequestBody TermRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long id = service.createTerm(
                body.code(), body.name(), body.startDate(), body.endDate(),
                body.status() == null ? "PLANNED" : body.status()
        );
        return ResponseEntity.created(URI.create("/api/v1/terms/" + id))
                .body(Map.of("termId", id));
    }

    @PutMapping("/terms/{id}")
    public ResponseEntity<Void> updateTerm(
            @PathVariable long id,
            @Valid @RequestBody TermUpdateRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        service.updateTerm(id, body.name(), body.startDate(), body.endDate(), body.status());
        return ResponseEntity.noContent().build();
    }

    public record CourseRequest(
            @NotBlank String code,
            @NotBlank String name,
            @NotNull @DecimalMin("0.1") @DecimalMax("99.9") BigDecimal credit
    ) {
    }

    public record CourseUpdateRequest(
            @NotBlank String name,
            @NotNull @DecimalMin("0.1") @DecimalMax("99.9") BigDecimal credit,
            @NotBlank String status
    ) {
    }

    public record TermRequest(
            @NotBlank String code,
            @NotBlank String name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            String status
    ) {
    }

    public record TermUpdateRequest(
            @NotBlank String name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotBlank String status
    ) {
    }
}
