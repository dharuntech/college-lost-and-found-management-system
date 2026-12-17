package com.college.lostfound.repository;

import com.college.lostfound.entity.FoundItem;
import com.college.lostfound.enums.ItemStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FoundItemRepository extends JpaRepository<FoundItem, Long> {
    Optional<FoundItem> findByItemCode(String itemCode);

    Optional<FoundItem> findBySourceSubmissionId(Long sourceSubmissionId);

    boolean existsByDemoKey(String demoKey);

    long countByStatus(ItemStatus status);

    List<FoundItem> findByReceivedByAdminId(Long adminUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from FoundItem r where r.id = :id")
    java.util.Optional<FoundItem> lockById(Long id);
}
