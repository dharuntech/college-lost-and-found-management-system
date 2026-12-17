package com.college.lostfound.repository;

import com.college.lostfound.entity.FoundItemSubmission;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface FoundItemSubmissionRepository extends JpaRepository<FoundItemSubmission, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from FoundItemSubmission r where r.id = :id")
    java.util.Optional<FoundItemSubmission> lockById(Long id);

    boolean existsBySubmissionFingerprint(String fingerprint);
}
