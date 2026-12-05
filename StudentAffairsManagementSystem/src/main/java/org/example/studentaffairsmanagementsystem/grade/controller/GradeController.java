package org.example.studentaffairsmanagementsystem.grade.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.example.studentaffairsmanagementsystem.grade.entity.GradeModels;
import org.example.studentaffairsmanagementsystem.grade.service.GradeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class GradeController {
    private final GradeService service;
    private final SessionAuthentication authentication;

    public GradeController(GradeService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @GetMapping("/offerings/{offeringId}/grades")
    public List<GradeModels.GradeRow> offeringGrades(
            @PathVariable long offeringId, HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(
                request, Role.TEACHER, Role.ADMIN
        );
        return service.offeringGrades(actor, offeringId);
    }

    @PutMapping("/enrollments/{enrollmentId}/grade")
    public GradeModels.GradeRow save(
            @PathVariable long enrollmentId,
            @Valid @RequestBody GradeRequest body,
            HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(
                request, Role.TEACHER, Role.ADMIN
        );
        return service.save(actor, enrollmentId, body.usualScore(), body.examScore());
    }

    @PostMapping("/enrollments/{enrollmentId}/grade/publish")
    public GradeModels.GradeRow publish(
            @PathVariable long enrollmentId, HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(
                request, Role.TEACHER, Role.ADMIN
        );
        return service.publish(actor, enrollmentId);
    }

    @PostMapping("/enrollments/{enrollmentId}/grade/withdraw")
    public GradeModels.GradeRow withdraw(
            @PathVariable long enrollmentId, HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(
                request, Role.TEACHER, Role.ADMIN
        );
        return service.withdraw(actor, enrollmentId);
    }

    @GetMapping("/me/grades")
    public List<GradeModels.GradeRow> myGrades(HttpServletRequest request) {
        return service.myGrades(authentication.requireRole(request, Role.STUDENT));
    }

    public record GradeRequest(
            @DecimalMin("0") @DecimalMax("100") BigDecimal usualScore,
            @DecimalMin("0") @DecimalMax("100") BigDecimal examScore
    ) {
    }
}
