package org.example.studentaffairsmanagementsystem.organization.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
@RequestMapping("/api/v1/organizations")
public class OrganizationController {
    private final OrganizationService service;
    private final SessionAuthentication authentication;

    public OrganizationController(OrganizationService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @GetMapping("/colleges")
    public List<OrganizationModels.College> colleges(HttpServletRequest request) {
        authentication.require(request);
        return service.colleges();
    }

    @PostMapping("/colleges")
    public ResponseEntity<Map<String, Object>> createCollege(
            @Valid @RequestBody CollegeRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long id = service.createCollege(body.code(), body.name());
        return ResponseEntity.created(URI.create("/api/v1/organizations/colleges/" + id))
                .body(Map.of("collegeId", id));
    }

    @PutMapping("/colleges/{id}")
    public ResponseEntity<Void> updateCollege(
            @PathVariable long id,
            @Valid @RequestBody CollegeUpdateRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        service.updateCollege(id, body.name(), body.status());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/majors")
    public List<OrganizationModels.Major> majors(
            @RequestParam(required = false) Long collegeId,
            HttpServletRequest request
    ) {
        authentication.require(request);
        return service.majors(collegeId);
    }

    @PostMapping("/majors")
    public ResponseEntity<Map<String, Object>> createMajor(
            @Valid @RequestBody MajorRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long id = service.createMajor(body.collegeId(), body.code(), body.name());
        return ResponseEntity.created(URI.create("/api/v1/organizations/majors/" + id))
                .body(Map.of("majorId", id));
    }

    @PutMapping("/majors/{id}")
    public ResponseEntity<Void> updateMajor(
            @PathVariable long id,
            @Valid @RequestBody NamedStatusUpdate body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        service.updateMajor(id, body.name(), body.status());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/classes")
    public List<OrganizationModels.ClassGroup> classes(
            @RequestParam(required = false) Long majorId,
            HttpServletRequest request
    ) {
        authentication.require(request);
        return service.classes(majorId);
    }

    @PostMapping("/classes")
    public ResponseEntity<Map<String, Object>> createClass(
            @Valid @RequestBody ClassRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long id = service.createClass(body.majorId(), body.code(), body.name(), body.entryYear());
        return ResponseEntity.created(URI.create("/api/v1/organizations/classes/" + id))
                .body(Map.of("classId", id));
    }

    @PutMapping("/classes/{id}")
    public ResponseEntity<Void> updateClass(
            @PathVariable long id,
            @Valid @RequestBody NamedStatusUpdate body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        service.updateClass(id, body.name(), body.status());
        return ResponseEntity.noContent().build();
    }

    public record CollegeRequest(@NotBlank String code, @NotBlank String name) {
    }

    public record CollegeUpdateRequest(@NotBlank String name, @NotBlank String status) {
    }

    public record MajorRequest(@NotNull Long collegeId, @NotBlank String code, @NotBlank String name) {
    }

    public record ClassRequest(
            @NotNull Long majorId,
            @NotBlank String code,
            @NotBlank String name,
            @NotNull Integer entryYear
    ) {
    }

    public record NamedStatusUpdate(@NotBlank String name, @NotBlank String status) {
    }
}
