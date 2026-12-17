package com.college.lostfound.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "storage_locations")
@Getter
@Setter
@NoArgsConstructor
public class StorageLocation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String locationCode;
    private String building;
    private String floor;
    private String room;
    private String cabinet;
    private String shelf;
    private String locker;
    private String box;
    private String description;
    private Boolean active = Boolean.TRUE;
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        if (active == null) active = Boolean.TRUE;
    }
}
