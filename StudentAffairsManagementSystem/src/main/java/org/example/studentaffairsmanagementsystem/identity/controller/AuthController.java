package org.example.studentaffairsmanagementsystem.identity.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.example.studentaffairsmanagementsystem.identity.service.IdentityService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final IdentityService identityService;
    private final SessionAuthentication authentication;

    public AuthController(IdentityService identityService, SessionAuthentication authentication) {
        this.identityService = identityService;
        this.authentication = authentication;
    }

    @PostMapping("/login")
    public CurrentActor login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        CurrentActor actor = identityService.login(body.username(), body.password());
        authentication.signIn(request, actor);
        return actor;
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        authentication.signOut(request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public CurrentActor me(HttpServletRequest request) {
        CurrentActor current = authentication.require(request);
        CurrentActor refreshed = identityService.refreshActor(current);
        if (!refreshed.equals(current)) {
            authentication.signIn(request, refreshed);
        }
        return refreshed;
    }

    @PostMapping("/student-registration")
    public ResponseEntity<Map<String, Object>> registerStudent(
            @Valid @RequestBody StudentRegistrationRequest body
    ) {
        long userId = identityService.registerStudent(
                body.studentNo(), body.registrationToken(), body.username(), body.password()
        );
        return ResponseEntity.created(URI.create("/api/v1/admin/users/" + userId))
                .body(Map.of("userId", userId));
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {
    }

    public record StudentRegistrationRequest(
            @NotBlank String studentNo,
            @NotBlank String registrationToken,
            @NotBlank String username,
            @NotBlank @Size(min = 8, max = 72) String password
    ) {
    }
}
