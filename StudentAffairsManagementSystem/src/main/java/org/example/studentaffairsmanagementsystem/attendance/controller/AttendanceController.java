package org.example.studentaffairsmanagementsystem.attendance.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.example.studentaffairsmanagementsystem.attendance.entity.AttendanceModels;
import org.example.studentaffairsmanagementsystem.attendance.service.AttendanceService;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class AttendanceController {
    private final AttendanceService service;
    private final SessionAuthentication authentication;

    public AttendanceController(AttendanceService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @PostMapping("/offerings/{offeringId}/attendance-sessions")
    public ResponseEntity<Map<String, Object>> createSession(
            @PathVariable long offeringId,
            @Valid @RequestBody SessionRequest body,
            HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(request, Role.TEACHER, Role.ADMIN);
        long id = service.createSession(actor, offeringId, body.sessionDate(), body.sessionNo());
        return ResponseEntity.created(URI.create("/api/v1/attendance-sessions/" + id))
                .body(Map.of("sessionId", id));
    }

    @PutMapping("/attendance-sessions/{sessionId}/records")
    public ResponseEntity<Void> register(
            @PathVariable long sessionId,
            @Valid @RequestBody RecordsRequest body,
            HttpServletRequest request
    ) {
        CurrentActor actor = authentication.requireRole(request, Role.TEACHER, Role.ADMIN);
        List<AttendanceService.AttendanceEntry> entries = body.records().stream()
                .map(record -> new AttendanceService.AttendanceEntry(
                        record.enrollmentId(), record.status(), record.remark()
                ))
                .toList();
        service.register(actor, sessionId, entries);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/attendance-sessions/{sessionId}/complete")
    public ResponseEntity<Void> complete(
            @PathVariable long sessionId, HttpServletRequest request
    ) {
        service.complete(
                authentication.requireRole(request, Role.TEACHER, Role.ADMIN), sessionId
        );
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/attendance-sessions/{sessionId}/cancel")
    public ResponseEntity<Void> cancel(
            @PathVariable long sessionId, HttpServletRequest request
    ) {
        service.cancel(
                authentication.requireRole(request, Role.TEACHER, Role.ADMIN), sessionId
        );
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/offerings/{offeringId}/attendance")
    public List<AttendanceModels.SessionSummary> sessions(
            @PathVariable long offeringId, HttpServletRequest request
    ) {
        return service.sessions(
                authentication.requireRole(request, Role.TEACHER, Role.ADMIN),
                offeringId
        );
    }

    @GetMapping("/attendance-sessions/{sessionId}/records")
    public List<AttendanceModels.AttendanceRow> records(
            @PathVariable long sessionId, HttpServletRequest request
    ) {
        return service.sessionRecords(
                authentication.requireRole(request, Role.TEACHER, Role.ADMIN),
                sessionId
        );
    }

    @GetMapping("/me/attendance")
    public List<AttendanceModels.AttendanceRow> myAttendance(HttpServletRequest request) {
        return service.myAttendance(authentication.requireRole(request, Role.STUDENT));
    }

    @PatchMapping("/attendance-records/{attendanceId}")
    public ResponseEntity<Void> correct(
            @PathVariable long attendanceId,
            @Valid @RequestBody CorrectionRequest body,
            HttpServletRequest request
    ) {
        service.correctCompletedRecord(
                authentication.requireRole(request, Role.ADMIN),
                attendanceId, body.status(), body.remark()
        );
        return ResponseEntity.noContent().build();
    }

    public record SessionRequest(
            @NotNull LocalDate sessionDate,
            @Min(1) int sessionNo
    ) {
    }

    public record RecordsRequest(List<@Valid AttendanceEntryRequest> records) {
    }

    public record AttendanceEntryRequest(
            @NotNull Long enrollmentId,
            @NotBlank String status,
            String remark
    ) {
    }

    public record CorrectionRequest(
            @NotBlank String status,
            String remark
    ) {
    }
}
