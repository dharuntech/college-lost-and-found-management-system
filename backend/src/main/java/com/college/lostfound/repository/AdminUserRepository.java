package com.college.lostfound.repository;

import com.college.lostfound.entity.AdminUser;
import com.college.lostfound.enums.AdminRole;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.Optional;

public interface AdminUserRepository extends JpaRepository<AdminUser, Long> {
    Optional<AdminUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByActiveTrue();

    long countByRoleInAndActiveTrue(Collection<AdminRole> roles);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AdminUser r where r.id = :id")
    java.util.Optional<AdminUser> lockById(Long id);
}
