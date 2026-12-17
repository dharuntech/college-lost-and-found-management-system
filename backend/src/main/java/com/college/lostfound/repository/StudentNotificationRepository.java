package com.college.lostfound.repository;

import com.college.lostfound.entity.StudentNotification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentNotificationRepository extends JpaRepository<StudentNotification, Long> {
    List<StudentNotification> findByStudentUserIdOrderByCreatedAtDesc(Long studentUserId);

    Optional<StudentNotification> findByIdAndStudentUserId(Long id, Long studentUserId);

    long countByStudentUserIdAndIsReadFalse(Long studentUserId);
}
