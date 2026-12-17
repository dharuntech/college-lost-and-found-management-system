package com.college.lostfound.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "admin_profiles")
@Getter
@Setter
@NoArgsConstructor
public class AdminProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long adminUserId;
    private String department;
    private String designation;
    private String phoneNumber;
    private String officialEmail;
    private String building;
    private String floor;
    private String cabinNumber;
    private String officeHours;
    private Boolean publicContactEnabled = Boolean.TRUE;
}
