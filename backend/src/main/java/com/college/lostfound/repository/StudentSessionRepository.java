package com.college.lostfound.repository;

import com.college.lostfound.entity.StudentSession;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentSessionRepository extends JpaRepository<StudentSession, Long> {
    Optional<StudentSession> findByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);
}
