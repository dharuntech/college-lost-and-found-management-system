package com.college.lostfound.entity;

import com.college.lostfound.enums.ItemStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "found_items")
@Getter
@Setter
@NoArgsConstructor
public class FoundItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(updatable = false)
    private String itemCode;

    @Column(updatable = false)
    private Long sourceSubmissionId;

    private String itemName;
    private Long categoryId;
    private String brand;
    private String colour;
    private String publicDescription;
    private String privateDescription;
    private String foundLocation;
    private LocalDate foundDate;

    @Column(updatable = false)
    private Long receivedByAdminId;

    private Long responsibleAdminId;
    private Long storageLocationId;

    @Enumerated(EnumType.STRING)
    private ItemStatus status = ItemStatus.RECEIVED;

    @Column(updatable = false)
    private LocalDateTime receivedAt;

    private LocalDateTime publishedAt;
    private LocalDateTime returnedAt;

    @Column(updatable = false)
    private Boolean isDemo = Boolean.FALSE;

    @Column(updatable = false)
    private String demoKey;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
        if (receivedAt == null) receivedAt = createdAt;
        if (status == null) status = ItemStatus.RECEIVED;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
