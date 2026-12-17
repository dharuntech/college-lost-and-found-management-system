package com.college.lostfound.entity;

import com.college.lostfound.enums.MatchStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "lost_report_matches")
@Getter
@Setter
@NoArgsConstructor
public class LostReportMatch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long lostReportId;
    private Long submissionId;
    private Long finderStudentId;
    private Long selectedAdminId;
    private Long foundItemId;

    @Enumerated(EnumType.STRING)
    private MatchStatus matchStatus = MatchStatus.PENDING_RECEIPT;

    private String adminNotes = "";

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
        if (matchStatus == null) matchStatus = MatchStatus.PENDING_RECEIPT;
        if (adminNotes == null) adminNotes = "";
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
