package com.college.lostfound.repository;

import com.college.lostfound.entity.ReturnRecord;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReturnRecordRepository extends JpaRepository<ReturnRecord, Long> {
    List<ReturnRecord> findByItemIdOrderByCreatedAtDesc(Long itemId);
}
