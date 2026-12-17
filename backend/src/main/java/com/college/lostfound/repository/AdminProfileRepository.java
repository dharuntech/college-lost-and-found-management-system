package com.college.lostfound.repository;

import com.college.lostfound.entity.AdminProfile;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminProfileRepository extends JpaRepository<AdminProfile, Long> {
    Optional<AdminProfile> findByAdminUserId(Long adminUserId);
}
