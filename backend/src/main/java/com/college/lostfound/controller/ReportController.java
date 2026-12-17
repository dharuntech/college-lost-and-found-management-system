package com.college.lostfound.controller;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.service.ReportService;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** Dashboard statistics, reports, CSV exports and the audit log. */
@RestController
@RequestMapping("/api/admin")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return reportService.dashboard();
    }

    @GetMapping("/reports/summary")
    public Map<String, Object> summary(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String categoryId) {
        String resolvedFrom = validDate(from);
        String resolvedTo = validDate(to);
        return reportService.reportsSummary(
                resolvedFrom, resolvedTo, PublicController.parseLong(categoryId));
    }

    @GetMapping("/reports/items")
    public ResponseEntity<?> items(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String format) {
        boolean csv = "csv".equalsIgnoreCase(format);
        Map<String, Object> result =
                reportService.reportItems(
                        validDate(from),
                        validDate(to),
                        PublicController.parseLong(categoryId),
                        csv);
        return csv ? csvResponse(result) : ResponseEntity.ok(result);
    }

    @GetMapping("/reports/returns")
    public ResponseEntity<?> returns(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String format) {
        boolean csv = "csv".equalsIgnoreCase(format);
        Map<String, Object> result =
                reportService.reportReturns(
                        validDate(from),
                        validDate(to),
                        PublicController.parseLong(categoryId),
                        csv);
        return csv ? csvResponse(result) : ResponseEntity.ok(result);
    }

    @GetMapping("/returns")
    public Map<String, Object> returns(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String search) {
        AdminViews.PageResult<AdminViews.ReturnView> result =
                reportService.listReturns(
                        Math.max(page, 1), Math.min(Math.max(pageSize, 1), 50), search);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", result.getItems());
        body.put("page", result.getPage());
        body.put("pageSize", result.getPageSize());
        body.put("total", result.getTotal());
        body.put("totalPages", result.getTotalPages());
        return body;
    }

    @GetMapping("/activity-logs")
    public Map<String, Object> activityLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "25") int pageSize,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) String search) {
        return reportService.activityLogs(
                Math.max(page, 1), Math.min(Math.max(pageSize, 1), 100), actionType, search);
    }

    private ResponseEntity<String> csvResponse(Map<String, Object> result) {
        String csv = String.valueOf(result.get("csv"));
        String filename = String.valueOf(result.get("filename"));
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv);
    }

    private String validDate(String value) {
        if (value == null || value.isBlank()) return null;
        return java.time.LocalDate.parse(value).toString();
    }
}
