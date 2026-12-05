package org.example.studentaffairsmanagementsystem.offering.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.example.studentaffairsmanagementsystem.offering.service.OfferingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/offerings")
public class OfferingController {
    private final OfferingService service;
    private final SessionAuthentication authentication;

    public OfferingController(OfferingService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @GetMapping
    public List<OfferingModels.Offering> offerings(
            @RequestParam(required = false) Long termId,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String status,
            HttpServletRequest request
    ) {
        CurrentActor actor = authentication.require(request);
        return service.offerings(actor, termId, courseId, status);
    }

    @GetMapping("/open")
    public List<OfferingModels.OpenOffering> open(HttpServletRequest request) {
        return service.openForStudent(authentication.requireRole(request, Role.STUDENT));
    }

    @GetMapping("/{id}")
    public OfferingModels.Offering detail(@PathVariable long id, HttpServletRequest request) {
        return service.offering(authentication.require(request), id);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(
            @Valid @RequestBody OfferingRequest body,
            HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(request, Role.ADMIN);
        long id = service.create(actor, new OfferingService.OfferingCommand(
                body.offeringCode(), body.courseId(), body.termId(), body.teacherId(),
                body.targetClassId(), body.capacity(), body.status(), body.enrollOpenAt(),
                body.enrollCloseAt(), body.dropDeadline()
        ));
        return ResponseEntity.created(URI.create("/api/v1/offerings/" + id))
                .body(Map.of("offeringId", id));
    }

    @PutMapping("/{id}/capacity")
    public ResponseEntity<Void> updateCapacity(
            @PathVariable long id,
            @Valid @RequestBody CapacityRequest body,
            HttpServletRequest request
    ) {
        service.updateCapacity(authentication.requireRole(request, Role.ADMIN), id, body.capacity());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<Void> updateStatus(
            @PathVariable long id,
            @Valid @RequestBody StatusRequest body,
            HttpServletRequest request
    ) {
        service.changeStatus(authentication.requireRole(request, Role.ADMIN), id, body.status());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/enrollments")
    public ResponseEntity<Map<String, Object>> enroll(
            @PathVariable long id,
            HttpServletRequest request
    ) {
        long enrollmentId = service.enroll(
                authentication.requireRole(request, Role.STUDENT), id
        );
        return ResponseEntity.created(URI.create("/api/v1/enrollments/" + enrollmentId))
                .body(Map.of("enrollmentId", enrollmentId));
    }

    @DeleteMapping("/{id}/enrollments/me")
    public ResponseEntity<Void> drop(@PathVariable long id, HttpServletRequest request) {
        service.drop(authentication.requireRole(request, Role.STUDENT), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/enrollments")
    public List<OfferingModels.RosterMember> roster(
            @PathVariable long id, HttpServletRequest request
    ) {
        return service.roster(
                authentication.requireRole(request, Role.TEACHER, Role.ADMIN), id
        );
    }

    public record OfferingRequest(
            @NotBlank String offeringCode,
            @NotNull Long courseId,
            @NotNull Long termId,
            @NotNull Long teacherId,
            Long targetClassId,
            @Min(1) int capacity,
            String status,
            @NotNull LocalDateTime enrollOpenAt,
            @NotNull LocalDateTime enrollCloseAt,
            @NotNull LocalDateTime dropDeadline
    ) {
    }

    public record CapacityRequest(@Min(1) int capacity) {
    }

    public record StatusRequest(@NotBlank String status) {
    }
}
