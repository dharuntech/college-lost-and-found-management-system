package com.college.lostfound.repository;

import com.college.lostfound.entity.StudentUser;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentUserRepository extends JpaRepository<StudentUser, Long> {
    Optional<StudentUser> findByEmailIgnoreCase(String email);
}
