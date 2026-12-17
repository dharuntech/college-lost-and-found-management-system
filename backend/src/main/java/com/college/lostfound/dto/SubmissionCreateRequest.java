package com.college.lostfound.dto;

import jakarta.validation.constraints.*;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Constructor-bound multipart metadata. The finder cannot supply a status or item ID. */
public record SubmissionCreateRequest(
        @NotBlank @Size(max = 180) String itemName,
        @NotNull @Positive Long categoryId,
        @Size(max = 120) String brand,
        @Size(max = 80) String colour,
        @NotBlank @Size(min = 10, max = 2000) String description,
        @NotBlank @Size(max = 500) String identifyingDetails,
        @NotBlank @Size(max = 255) String foundLocation,
        @NotNull @PastOrPresent @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate foundDate,
        @NotBlank @Pattern(regexp = Requests.TIME) String foundTime,
        @NotBlank @Size(max = 150) String finderName,
        @Size(max = 60) String finderRegisterNumber,
        @NotBlank @Size(max = 120) String finderDepartment,
        @NotBlank @Pattern(regexp = Requests.PHONE) @Size(max = 40) String finderPhone,
        @NotNull @Positive Long selectedAdminId,
        @NotNull @AssertTrue Boolean alreadyHandedOver,
        @Positive Long lostReportId) {
    public SubmissionCreateRequest(
            String itemName,
            Long categoryId,
            String brand,
            String colour,
            String description,
            String identifyingDetails,
            String foundLocation,
            LocalDate foundDate,
            String foundTime,
            String finderName,
            String finderRegisterNumber,
            String finderDepartment,
            String finderPhone,
            Long selectedAdminId,
            Boolean alreadyHandedOver) {
        this(
                itemName,
                categoryId,
                brand,
                colour,
                description,
                identifyingDetails,
                foundLocation,
                foundDate,
                foundTime,
                finderName,
                finderRegisterNumber,
                finderDepartment,
                finderPhone,
                selectedAdminId,
                alreadyHandedOver,
                null);
    }
}
