package com.college.lostfound.controller;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.Requests;
import com.college.lostfound.service.SubmissionService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** Administrative handling of pending found-item submissions. */
@RestController
@RequestMapping("/api/admin/submissions")
public class SubmissionController {

    private final SubmissionService submissionService;

    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long selectedAdminId,
            @RequestParam(required = false) String awaiting) {
        // `awaiting=true` is a convenience filter for submissions still waiting for the
        // physical receipt confirmation (same behaviour as the public API contract).
        String effectiveStatus = "true".equalsIgnoreCase(awaiting) ? "SUBMITTED" : status;
        AdminViews.PageResult<AdminViews.SubmissionView> result =
                submissionService.list(
                        Math.max(page, 1),
                        Math.min(Math.max(pageSize, 1), 50),
                        effectiveStatus,
                        search,
                        selectedAdminId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", result.getItems());
        body.put("page", result.getPage());
        body.put("pageSize", result.getPageSize());
        body.put("total", result.getTotal());
        body.put("totalPages", result.getTotalPages());
        return body;
    }

    @GetMapping("/{id}")
    public AdminViews.SubmissionView get(@PathVariable Long id) {
        return submissionService.get(id);
    }

    @PutMapping("/{id}")
    public AdminViews.SubmissionView update(
            @PathVariable Long id,
            @Valid @RequestBody Requests.SubmissionUpdateRequest request,
            Authentication authentication) {
        return submissionService.update(AuthController.adminId(authentication), id, request);
    }

    @PostMapping("/{id}/confirm-receipt")
    public AdminViews.AdminRegistrationResult confirmReceipt(
            @PathVariable Long id,
            @Valid @RequestBody Requests.ConfirmReceiptRequest request,
            Authentication authentication) {
        return submissionService.confirmReceipt(
                AuthController.adminId(authentication), id, request);
    }

    @PostMapping("/{id}/reject")
    public AdminViews.SubmissionView reject(
            @PathVariable Long id,
            @Valid @RequestBody Requests.RejectRequest request,
            Authentication authentication) {
        return submissionService.reject(AuthController.adminId(authentication), id, request);
    }
}
