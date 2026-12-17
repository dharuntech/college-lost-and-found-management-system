package com.college.lostfound.entity;

import com.college.lostfound.enums.StudentStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "student_users")
@Getter
@Setter
@NoArgsConstructor
public class StudentUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(updatable = false)
    private String studentReference;

    private String fullName;
    private String email;
    private String department = "";
    private String registerNumber = "";

    @Enumerated(EnumType.STRING)
    private StudentStatus accountStatus = StudentStatus.ACTIVE;

    private Boolean emailVerified = Boolean.FALSE;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
    private LocalDateTime lastLoginAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
        if (accountStatus == null) accountStatus = StudentStatus.ACTIVE;
        if (emailVerified == null) emailVerified = Boolean.FALSE;
        if (department == null) department = "";
        if (registerNumber == null) registerNumber = "";
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
