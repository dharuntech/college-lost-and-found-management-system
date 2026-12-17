package com.college.lostfound.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "custody_logs")
@Getter
@Setter
@NoArgsConstructor
public class CustodyLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long itemId;
    private String actionType;
    private Long performedByAdminId;
    private Long previousLocationId;
    private Long newLocationId;
    private String description;
    private LocalDateTime eventTimestamp;

    @PrePersist
    void onCreate() {
        eventTimestamp = LocalDateTime.now();
    }
}
