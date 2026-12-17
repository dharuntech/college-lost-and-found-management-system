package com.college.lostfound.repository;

import com.college.lostfound.entity.StorageLocation;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface StorageLocationRepository extends JpaRepository<StorageLocation, Long> {
    Optional<StorageLocation> findByLocationCode(String locationCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StorageLocation r where r.id = :id")
    java.util.Optional<StorageLocation> lockById(Long id);
}
