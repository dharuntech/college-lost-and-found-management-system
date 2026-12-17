package com.college.lostfound.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "return_records")
@Getter
@Setter
@NoArgsConstructor
public class ReturnRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long itemId;
    private String receivingPersonName;
    private String receivingRegisterNumber;
    private String receivingDepartment = "";
    private String receivingPhone = "";
    private String idCardPhotoPath = "";
    private String qrCodeData = "";
    private Boolean idCardVerified = Boolean.FALSE;
    private Long handedOverByAdminId;
    private LocalDate handoverDate;
    private String handoverTime;
    private String notes;
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
