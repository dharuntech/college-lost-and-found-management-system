package com.college.lostfound.repository;

import com.college.lostfound.entity.LostReportMatch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LostReportMatchRepository extends JpaRepository<LostReportMatch, Long> {
    Optional<LostReportMatch> findBySubmissionId(Long submissionId);

    Optional<LostReportMatch> findByFoundItemId(Long foundItemId);

    List<LostReportMatch> findByLostReportIdOrderByCreatedAtDesc(Long lostReportId);
}
