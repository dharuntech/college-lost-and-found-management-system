package com.college.lostfound.repository;

import com.college.lostfound.entity.ItemCategory;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ItemCategoryRepository extends JpaRepository<ItemCategory, Long> {
    Optional<ItemCategory> findByCategoryNameIgnoreCase(String categoryName);

    boolean existsByCategoryNameIgnoreCase(String categoryName);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ItemCategory r where r.id = :id")
    java.util.Optional<ItemCategory> lockById(Long id);
}
