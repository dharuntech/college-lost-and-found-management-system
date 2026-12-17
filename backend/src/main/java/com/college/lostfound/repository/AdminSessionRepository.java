package com.college.lostfound.repository;

import com.college.lostfound.entity.AdminSession;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminSessionRepository extends JpaRepository<AdminSession, Long> {
    Optional<AdminSession> findByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);

    void deleteByAdminUserId(Long adminUserId);
}
