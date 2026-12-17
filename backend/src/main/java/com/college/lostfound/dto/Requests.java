package com.college.lostfound.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Explicit input contracts. Item codes, lifecycle state and audit actors are never client fields.
 */
public final class Requests {
    private Requests() {}

    public static final String TIME = "(?:[01]\\d|2[0-3]):[0-5]\\d";
    public static final String PHONE = "(?=(?:\\D*\\d){6,16}\\D*$)\\+?[0-9() -]+";

    public record LoginRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 190) String email,
            @NotBlank @Size(max = 72) String password) {}

    public record AdminVerifyRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 190) String email) {}

    public record StudentLoginRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 190) String email) {}

    public record StudentProfileUpdateRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Size(max = 120) String department,
            @Size(max = 60) String registerNumber) {}

    public record ProfileUpdateRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 190) String email,
            @Size(max = 120) String department,
            @Size(max = 120) String designation,
            @Size(max = 40) String phoneNumber,
            @Email @Size(max = 190) String officialEmail,
            @Size(max = 120) String building,
            @Size(max = 60) String floor,
            @Size(max = 60) String cabinNumber,
            @Size(max = 120) String officeHours,
            Boolean publicContactEnabled,
            @Size(max = 72) String currentPassword,
            @Size(max = 72) String newPassword) {}

    public record SubmissionUpdateRequest(
            @NotBlank @Size(max = 180) String itemName,
            @NotNull @Positive Long categoryId,
            @Size(max = 120) String brand,
            @Size(max = 80) String colour,
            @NotBlank @Size(min = 10, max = 2000) String description,
            @Size(max = 500) String identifyingDetails,
            @NotBlank @Size(max = 255) String foundLocation,
            @NotNull @PastOrPresent LocalDate foundDate,
            @NotBlank @Pattern(regexp = TIME) String foundTime,
            @NotNull @Positive Long selectedAdminId,
            @Size(max = 2000) String internalNotes,
            @Size(max = 150) String finderName) {}

    public record ConfirmReceiptRequest(
            @NotNull @Positive Long storageLocationId,
            @NotNull @Positive Long receivedByAdminId,
            @NotNull LocalDateTime receivedAt,
            @NotNull @AssertTrue Boolean receiptConfirmed,
            @NotBlank @Size(min = 10, max = 2000) String publicDescription,
            @Size(max = 2000) String privateDescription,
            @Size(max = 500) String receiptNote,
            Boolean publish) {}

    public record RejectRequest(@NotBlank @Size(min = 4, max = 1000) String reason) {}

    public record ItemRequest(
            @NotBlank @Size(max = 180) String itemName,
            @NotNull @Positive Long categoryId,
            @Size(max = 120) String brand,
            @Size(max = 80) String colour,
            @NotBlank @Size(min = 10, max = 2000) String publicDescription,
            @Size(max = 2000) String privateDescription,
            @NotBlank @Size(max = 255) String foundLocation,
            @NotNull @PastOrPresent LocalDate foundDate,
            @NotNull @Positive @JsonAlias("responsibleAdminId") Long receivedByAdminId,
            @NotNull @Positive Long storageLocationId,
            LocalDateTime receivedAt,
            Boolean receiptConfirmed,
            Boolean publish) {}

    public record MoveRequest(
            @NotNull @Positive Long storageLocationId, @Size(max = 500) String description) {}

    public record ReturnItemRequest(
            @NotBlank @Size(max = 180) String receivingPersonName,
            @Size(max = 60) String receivingRegisterNumber,
            @Size(max = 120) String receivingDepartment,
            @Pattern(regexp = "(^$|" + PHONE + ")") @Size(max = 40) String receivingPhone,
            @Size(max = 255) String qrCodeData,
            Boolean idCardVerified,
            @NotNull @Positive Long handedOverByAdminId,
            @NotNull @PastOrPresent LocalDate handoverDate,
            @NotBlank @Pattern(regexp = TIME) String handoverTime,
            @Size(max = 2000) String notes,
            @NotNull @AssertTrue Boolean handoverConfirmed) {
        public ReturnItemRequest(
                String receivingPersonName,
                String receivingRegisterNumber,
                Long handedOverByAdminId,
                LocalDate handoverDate,
                String handoverTime,
                String notes,
                Boolean handoverConfirmed) {
            this(
                    receivingPersonName,
                    receivingRegisterNumber,
                    "",
                    "",
                    "",
                    Boolean.TRUE,
                    handedOverByAdminId,
                    handoverDate,
                    handoverTime,
                    notes,
                    handoverConfirmed);
        }
    }

    public record StorageRequest(
            @NotBlank @Size(max = 120) String building,
            @NotBlank @Size(max = 60) String floor,
            @NotBlank @Size(max = 120) String room,
            @Size(max = 60) String cabinet,
            @Size(max = 60) String shelf,
            @Size(max = 60) String locker,
            @Size(max = 60) String box,
            @Size(max = 500) String description,
            Boolean active) {}

    public record DirectoryRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Email @Size(max = 190) String email,
            @Size(max = 120) String department,
            @Size(max = 120) String designation,
            @NotBlank @Pattern(regexp = PHONE) @Size(max = 40) String phoneNumber,
            @Email @Size(max = 190) String officialEmail,
            @Size(max = 120) String building,
            @Size(max = 60) String floor,
            @Size(max = 60) String cabinNumber,
            @Size(max = 120) String officeHours,
            Boolean publicContactEnabled,
            Boolean portalAccess,
            @Size(max = 72) String password) {}

    public record StatusRequest(@NotNull Boolean active) {}

    public record ReassignRequest(@NotNull @Positive Long toAdminId) {}

    public record CategoryRequest(
            @NotBlank @Size(max = 120) String categoryName,
            @Size(max = 500) String description,
            Boolean active) {}

    public record SettingsRequest(
            @NotBlank @Size(max = 120) String siteName,
            @NotBlank @Size(max = 180) String collegeName,
            @Email @Size(max = 190) String supportEmail,
            @Size(max = 120) String defaultOfficeHours,
            @Size(max = 600) String publicNotice,
            @Min(1) @Max(10) Integer maxImageSizeMb,
            @Min(1) @Max(5) Integer maxImagesPerSubmission) {}
}
