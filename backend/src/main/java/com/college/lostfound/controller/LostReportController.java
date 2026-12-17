package com.college.lostfound.controller;

import com.college.lostfound.dto.Requests;
import com.college.lostfound.service.LostReportService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/student")
public class LostReportController {

    private final LostReportService service;

    public record LostReportForm(
            @NotBlank @Size(max = 180) String itemName,
            @NotNull @Positive Long categoryId,
            @Size(max = 120) String brand,
            @Size(max = 80) String colour,
            @NotBlank @Size(min = 10, max = 2000) String description,
            @Size(max = 1000) String privateIdentifyingDetails,
            @NotBlank @Size(max = 255) String lostLocation,
            @NotNull @PastOrPresent @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate lostDate,
            @Pattern(regexp = "(^$|" + Requests.TIME + ")") String lostTime) {}

    @GetMapping("/lost-reports")
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "9") int pageSize,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String location,
            Authentication authentication) {
        return service.listActiveReports(
                StudentController.studentId(authentication),
                Math.min(Math.max(page, 1), 1000000),
                Math.min(Math.max(pageSize, 1), 36),
                search,
                categoryId,
                location);
    }

    @GetMapping("/lost-reports/mine")
    public Map<String, Object> mine(Authentication authentication) {
        return Map.of("reports", service.listMyReports(StudentController.studentId(authentication)));
    }

    @GetMapping("/lost-reports/{id}")
    public Map<String, Object> get(@PathVariable Long id, Authentication authentication) {
        return Map.of(
                "report", service.getReport(id, StudentController.studentId(authentication)));
    }

    @PostMapping(value = "/lost-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> create(
            @Valid @ModelAttribute LostReportForm form,
            @RequestParam(value = "photo", required = false) MultipartFile photo,
            Authentication authentication) {
        var input =
                new LostReportService.LostReportInput(
                        form.itemName(),
                        form.categoryId(),
                        form.brand(),
                        form.colour(),
                        form.description(),
                        form.privateIdentifyingDetails(),
                        form.lostLocation(),
                        form.lostDate(),
                        form.lostTime());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createReport(StudentController.studentId(authentication), input, photo));
    }

    @PutMapping("/lost-reports/{id}")
    public Map<String, Object> update(
            @PathVariable Long id,
            @Valid @RequestBody LostReportForm form,
            Authentication authentication) {
        var input =
                new LostReportService.LostReportInput(
                        form.itemName(),
                        form.categoryId(),
                        form.brand(),
                        form.colour(),
                        form.description(),
                        form.privateIdentifyingDetails(),
                        form.lostLocation(),
                        form.lostDate(),
                        form.lostTime());
        return Map.of(
                "report",
                service.updateReport(StudentController.studentId(authentication), id, input));
    }

    @PostMapping("/lost-reports/{id}/close")
    public Map<String, Object> close(@PathVariable Long id, Authentication authentication) {
        return service.closeReport(StudentController.studentId(authentication), id);
    }

    @GetMapping("/notifications")
    public Map<String, Object> notifications(Authentication authentication) {
        return service.listNotifications(StudentController.studentId(authentication));
    }

    @PatchMapping("/notifications/{id}/read")
    public Map<String, Object> markRead(@PathVariable Long id, Authentication authentication) {
        return service.markNotificationRead(StudentController.studentId(authentication), id);
    }

    @PatchMapping("/notifications/read-all")
    public Map<String, Object> markAllRead(Authentication authentication) {
        return service.markAllNotificationsRead(StudentController.studentId(authentication));
    }
}
