package com.college.lostfound.entity;

import com.college.lostfound.enums.LostReportStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "lost_item_reports")
@Getter
@Setter
@NoArgsConstructor
public class LostItemReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(updatable = false)
    private String reportReference;

    @Column(updatable = false)
    private Long studentUserId;

    private String itemName;
    private Long categoryId;
    private String brand = "";
    private String colour = "";
    private String description;
    private String privateIdentifyingDetails = "";
    private String lostLocation;
    private LocalDate lostDate;
    private String lostTime = "";
    private String photoPath = "";

    @Enumerated(EnumType.STRING)
    private LostReportStatus status = LostReportStatus.OPEN;

    private Long matchedSubmissionId;
    private Long matchedItemId;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
        if (status == null) status = LostReportStatus.OPEN;
        if (brand == null) brand = "";
        if (colour == null) colour = "";
        if (lostTime == null) lostTime = "";
        if (photoPath == null) photoPath = "";
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
