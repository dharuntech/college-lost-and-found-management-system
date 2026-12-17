package com.college.lostfound.entity;

import com.college.lostfound.enums.SubmissionStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "found_item_submissions")
@Getter
@Setter
@NoArgsConstructor
public class FoundItemSubmission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(updatable = false)
    private String submissionReference;

    @Column(updatable = false)
    private String submissionFingerprint;

    private String finderName;
    private String finderRegisterNumber;
    private String finderDepartment;
    private String finderPhone;
    private String itemName;
    private Long categoryId;
    private String brand;
    private String colour;
    private String description;
    private String identifyingDetails;
    private String foundLocation;
    private LocalDate foundDate;
    private String foundTime;
    private Long selectedAdminId;
    private Long studentUserId;
    private Long lostReportId;

    @Enumerated(EnumType.STRING)
    private SubmissionStatus submissionStatus = SubmissionStatus.SUBMITTED;

    private String internalNotes;
    private String rejectionReason;
    private LocalDateTime receivedConfirmationAt;

    @Column(updatable = false)
    private LocalDateTime submittedAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        submittedAt = LocalDateTime.now();
        updatedAt = submittedAt;
        if (submissionStatus == null) submissionStatus = SubmissionStatus.SUBMITTED;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
