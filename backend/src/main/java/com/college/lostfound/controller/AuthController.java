package com.college.lostfound.controller;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.Requests;
import com.college.lostfound.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService service;

    @Value("${app.admin.session-cookie}")
    private String cookieName;

    @Value("${app.secure-cookies}")
    private boolean secureCookies;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @GetMapping("/public/csrf")
    public ResponseEntity<?> csrf(CsrfToken token) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("headerName", token.getHeaderName(), "token", token.getToken()));
    }

    @PostMapping("/admin/auth/verify")
    public ResponseEntity<?> verifyAdmin(@Valid @RequestBody Requests.AdminVerifyRequest request) {
        service.verifyAdminAccount(request.fullName(), request.email());
        return ResponseEntity.ok(
                Map.of(
                        "authorized",
                        true,
                        "fullName",
                        request.fullName().trim(),
                        "email",
                        request.email().trim().toLowerCase()));
    }

    @PostMapping("/admin/auth/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody Requests.LoginRequest request, HttpServletRequest servlet) {
        var session = service.login(request.fullName(), request.email(), request.password());
        var profile = session.profile();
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
                .body(
                        Map.of(
                                "profile",
                                profile,
                                "admin",
                                Map.of(
                                        "id",
                                        profile.getId(),
                                        "fullName",
                                        profile.getFullName(),
                                        "email",
                                        profile.getEmail(),
                                        "role",
                                        profile.getRole())));
    }

    @PostMapping("/admin/auth/logout")
    public ResponseEntity<?> logout(
            @CookieValue(name = "${app.admin.session-cookie}") String token,
            Authentication authentication,
            HttpServletRequest request) {
        service.logout(token, adminId(authentication));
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

    @GetMapping("/admin/auth/profile")
    public AdminViews.ProfileView profile(Authentication authentication) {
        return service.profile(adminId(authentication));
    }

    @PutMapping("/admin/auth/profile")
    public AdminViews.ProfileView updateProfile(
            @Valid @RequestBody Requests.ProfileUpdateRequest request,
            @CookieValue(name = "${app.admin.session-cookie}") String token,
            Authentication authentication) {
        return service.updateProfile(adminId(authentication), request, token);
    }

    static Long adminId(Authentication authentication) {
        return (Long) authentication.getPrincipal();
    }
}
