package com.college.lostfound.repository;

import com.college.lostfound.entity.LostItemReport;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface LostItemReportRepository extends JpaRepository<LostItemReport, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from LostItemReport r where r.id = :id")
    Optional<LostItemReport> lockById(Long id);
}
