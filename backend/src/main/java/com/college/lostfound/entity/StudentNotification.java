package com.college.lostfound.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "student_notifications")
@Getter
@Setter
@NoArgsConstructor
public class StudentNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long studentUserId;
    private Long lostReportId;
    private Long matchId;
    private String notificationType;
    private String title;
    private String message;
    private String reportReference = "";
    private String itemName = "";
    private String adminName = "";
    private String itemCode = "";
    private String matchStatus = "";
    private Boolean isRead = Boolean.FALSE;
    private LocalDateTime readAt;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        if (isRead == null) isRead = Boolean.FALSE;
    }
}
