package org.example.studentaffairsmanagementsystem.identity.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.example.studentaffairsmanagementsystem.identity.service.IdentityService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminIdentityController {
    private final IdentityService identityService;
    private final SessionAuthentication authentication;

    public AdminIdentityController(IdentityService identityService, SessionAuthentication authentication) {
        this.identityService = identityService;
        this.authentication = authentication;
    }

    @PostMapping("/users/teachers")
    public ResponseEntity<Map<String, Object>> createTeacherAccount(
            @Valid @RequestBody TeacherAccountRequest body,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        long userId = identityService.createTeacherAccount(
                body.teacherId(), body.username(), body.password()
        );
        return ResponseEntity.created(URI.create("/api/v1/admin/users/" + userId))
                .body(Map.of("userId", userId));
    }

    @PostMapping("/students/{studentId}/registration-token")
    public IdentityService.IssuedRegistrationCredential issueStudentToken(
            @PathVariable long studentId,
            HttpServletRequest request
    ) {
        authentication.requireRole(request, Role.ADMIN);
        return identityService.issueStudentCredential(studentId);
    }

    public record TeacherAccountRequest(
            @NotNull Long teacherId,
            @NotBlank String username,
            @NotBlank @Size(min = 8, max = 72) String password
    ) {
    }
}
