package com.college.lostfound.repository;

import com.college.lostfound.entity.ItemImage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItemImageRepository extends JpaRepository<ItemImage, Long> {
    List<ItemImage> findBySubmissionIdOrderByIdAsc(Long submissionId);

    List<ItemImage> findByItemIdOrderByIdAsc(Long itemId);

    Optional<ItemImage> findByIdAndItemId(Long id, Long itemId);

    long countByItemId(Long itemId);
}
