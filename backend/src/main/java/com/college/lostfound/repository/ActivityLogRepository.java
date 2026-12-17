package com.college.lostfound.repository;

import com.college.lostfound.entity.ActivityLog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {}
