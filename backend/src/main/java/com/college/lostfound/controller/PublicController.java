package com.college.lostfound.controller;

import com.college.lostfound.dto.SubmissionCreateRequest;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.service.PublicService;
import com.college.lostfound.service.StudentAuthService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public")
public class PublicController {
    private final PublicService service;
    private final StudentAuthService studentAuth;

    @Value("${app.student.session-cookie}")
    private String studentCookieName;

    @GetMapping("/items")
    public Object items(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "8") int pageSize,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "newest") String sort) {
        return service.listItems(
                Math.min(Math.max(page, 1), 1000000),
                Math.min(Math.max(pageSize, 1), 36),
                search,
                categoryId,
                location,
                dateFrom,
                dateTo,
                sort);
    }

    @GetMapping("/items/{itemCode}")
    public Object item(@PathVariable String itemCode) {
        return Map.of("item", service.getItem(itemCode));
    }

    @GetMapping("/categories")
    public Object categories(@RequestParam(defaultValue = "false") boolean listing) {
        return Map.of("categories", service.listCategories(listing));
    }

    @GetMapping("/admins")
    public Object admins() {
        return Map.of("admins", service.listAdmins());
    }

    @GetMapping("/admins/{adminId}")
    public Object admin(@PathVariable Long adminId) {
        return Map.of("admin", service.getAdmin(adminId));
    }

    @GetMapping("/branding")
    public Object branding() {
        return service.branding();
    }

    @GetMapping("/stats")
    public Object stats() {
        return service.stats();
    }

    @PostMapping(value = "/found-submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> submit(
            @Valid @ModelAttribute SubmissionCreateRequest request,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            @CookieValue(name = "${app.student.session-cookie}", required = false)
                    String studentToken,
            Authentication authentication) {
        Long studentUserId = null;
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                        .anyMatch(a -> "ROLE_STUDENT".equals(a.getAuthority()))
                && authentication.getPrincipal() instanceof Long id) {
            studentUserId = id;
        } else if (studentToken != null && studentToken.matches("[a-f0-9]{64}")) {
            studentUserId = studentAuth.resolveStudentId(studentToken);
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createSubmission(request, images, studentUserId));
    }

    static Long parseLong(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            throw ApiException.badRequest("Enter a valid numeric identifier.");
        }
    }
}
