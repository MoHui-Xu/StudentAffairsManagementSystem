package org.example.studentaffairsmanagementsystem.organization.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.example.studentaffairsmanagementsystem.organization.entity.OrganizationModels;
import org.example.studentaffairsmanagementsystem.organization.service.OrganizationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class PeopleController {
    private final OrganizationService service;
    private final SessionAuthentication authentication;

    public PeopleController(OrganizationService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @GetMapping("/students")
    public List<OrganizationModels.Student> students(
            @RequestParam(required = false) Long classId,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        return service.students(classId);
    }

    @GetMapping("/students/me")
    public OrganizationModels.Student meStudent(HttpServletRequest request) {
        CurrentActor actor = authentication.requireRole(request, Role.STUDENT);
        return service.studentByUser(actor.userId());
    }

    @PostMapping("/students")
    public ResponseEntity<Map<String, Object>> createStudent(
            @Valid @RequestBody StudentRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long id = service.createStudent(body.classId(), body.studentNo(), body.name(), body.gender());
        return ResponseEntity.created(URI.create("/api/v1/students/" + id))
                .body(Map.of("studentId", id));
    }

    @PutMapping("/students/{id}")
    public ResponseEntity<Void> updateStudent(
            @PathVariable long id,
            @Valid @RequestBody StudentUpdateRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        service.updateStudent(id, body.name(), body.gender(), body.status());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/teachers")
    public List<OrganizationModels.Teacher> teachers(
            @RequestParam(required = false) Long collegeId,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        return service.teachers(collegeId);
    }

    @GetMapping("/teachers/me")
    public OrganizationModels.Teacher meTeacher(HttpServletRequest request) {
        CurrentActor actor = authentication.requireRole(request, Role.TEACHER);
        return service.teacherByUser(actor.userId());
    }

    @PostMapping("/teachers")
    public ResponseEntity<Map<String, Object>> createTeacher(
            @Valid @RequestBody TeacherRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long id = service.createTeacher(body.collegeId(), body.teacherNo(), body.name(), body.title());
        return ResponseEntity.created(URI.create("/api/v1/teachers/" + id))
                .body(Map.of("teacherId", id));
    }

    @PutMapping("/teachers/{id}")
    public ResponseEntity<Void> updateTeacher(
            @PathVariable long id,
            @Valid @RequestBody TeacherUpdateRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        service.updateTeacher(id, body.name(), body.title(), body.status());
        return ResponseEntity.noContent().build();
    }

    public record StudentRequest(
            @NotNull Long classId,
            @NotBlank String studentNo,
            @NotBlank String name,
            String gender
    ) {
    }

    public record StudentUpdateRequest(
            @NotBlank String name,
            @NotBlank String gender,
            @NotBlank String status
    ) {
    }

    public record TeacherRequest(
            Long collegeId,
            @NotBlank String teacherNo,
            @NotBlank String name,
            String title
    ) {
    }

    public record TeacherUpdateRequest(
            @NotBlank String name,
            String title,
            @NotBlank String status
    ) {
    }
}
