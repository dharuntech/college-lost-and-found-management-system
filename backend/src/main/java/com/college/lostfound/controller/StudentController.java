package com.college.lostfound.controller;

import com.college.lostfound.dto.Requests;
import com.college.lostfound.service.StudentAuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final StudentAuthService service;

    @Value("${app.student.session-cookie}")
    private String cookieName;

    @Value("${app.secure-cookies}")
    private boolean secureCookies;

    public StudentController(StudentAuthService service) {
        this.service = service;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody Requests.StudentLoginRequest request,
            HttpServletRequest servlet) {
        var session = service.login(request.fullName(), request.email());
        ResponseCookie cookie =
                ResponseCookie.from(cookieName, session.token())
                        .httpOnly(true)
                        .secure(secureCookies || servlet.isSecure())
                        .sameSite("Lax")
                        .path("/")
                        .maxAge(Duration.between(LocalDateTime.now(), session.expiresAt()))
                        .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Map.of("profile", session.profile(), "otpRequired", service.isOtpRequired()));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<?> logout(
            @CookieValue(name = "${app.student.session-cookie}") String token,
            Authentication authentication,
            HttpServletRequest request) {
        service.logout(token, studentId(authentication));
        var cookie =
                ResponseCookie.from(cookieName, "")
                        .httpOnly(true)
                        .secure(secureCookies || request.isSecure())
                        .sameSite("Lax")
                        .path("/")
                        .maxAge(0)
                        .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Map.of("ok", true));
    }

    @GetMapping("/profile")
    public Map<String, Object> profile(Authentication authentication) {
        return Map.of("profile", service.profile(studentId(authentication)));
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @Valid @RequestBody Requests.StudentProfileUpdateRequest request,
            Authentication authentication) {
        return Map.of("profile", service.updateProfile(studentId(authentication), request));
    }

    @GetMapping("/submissions")
    public Map<String, Object> submissions(Authentication authentication) {
        return Map.of("submissions", service.listSubmissions(studentId(authentication)));
    }

    public static Long studentId(Authentication authentication) {
        return (Long) authentication.getPrincipal();
    }
}
