package com.college.lostfound.service;

import com.college.lostfound.dto.Requests;
import com.college.lostfound.entity.*;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.*;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;

/** Hold locks on the selected references until the administrative operation commits. */
@Service
@RequiredArgsConstructor
public class Rules {
    private final AdminUserRepository users;
    private final AdminProfileRepository profiles;
    private final StorageLocationRepository locations;
    private final ItemCategoryRepository categories;
    private final JdbcTemplate jdbc;

    public AdminUser activeAdmin(Long id) {
        return users.lockById(id)
                .filter(AdminUser::getActive)
                .orElseThrow(() -> ApiException.badRequest("Select an active administrator."));
    }

    public AdminUser custodian(Long id) {
        AdminUser user = activeAdmin(id);
        AdminProfile p =
                profiles.findByAdminUserId(id)
                        .filter(AdminProfile::getPublicContactEnabled)
                        .orElseThrow(
                                () ->
                                        ApiException.badRequest(
                                                "Select an administrator with public contact"
                                                    + " details."));
        validateProfile(p);
        return user;
    }

    public void validateProfile(AdminProfile p) {
        String phone = PublicService.nvl(p.getPhoneNumber()).trim();
        if (!phone.isEmpty() && !phone.matches(Requests.PHONE)) {
            throw ApiException.badRequest("Enter a valid official phone number.");
        }
        if (Boolean.TRUE.equals(p.getPublicContactEnabled())
                && Stream.of(
                                p.getDepartment(),
                                p.getDesignation(),
                                phone,
                                p.getBuilding(),
                                p.getFloor(),
                                p.getCabinNumber())
                        .anyMatch(v -> v == null || v.isBlank())) {
            throw ApiException.badRequest(
                    "A public contact needs a department, designation, phone, building, floor and"
                        + " office number.");
        }
    }

    public void requireUnassigned(Long id) {
        Long count =
                jdbc.queryForObject(
                        """
SELECT (SELECT COUNT(*) FROM found_items WHERE responsible_admin_id=? AND status IN ('RECEIVED','AVAILABLE'))
     + (SELECT COUNT(*) FROM found_item_submissions WHERE selected_admin_id=? AND submission_status='SUBMITTED')
""",
                        Long.class,
                        id,
                        id);
        if (count != null && count > 0) {
            throw ApiException.conflict(
                    "Reassign this administrator’s open items and pending submissions before"
                        + " disabling their contact.");
        }
    }

    public void activeCategory(Long id) {
        if (categories.lockById(id).filter(ItemCategory::getActive).isEmpty()) {
            throw ApiException.badRequest("Select an active category.");
        }
    }

    public StorageLocation activeStorage(Long id) {
        return locations
                .lockById(id)
                .filter(StorageLocation::getActive)
                .orElseThrow(() -> ApiException.badRequest("Select an active storage location."));
    }

    public static LocalDateTime receipt(
            Boolean confirmed, LocalDateTime receivedAt, LocalDate found) {
        if (!Boolean.TRUE.equals(confirmed) || receivedAt == null) {
            throw ApiException.badRequest(
                    "Confirm physical receipt and secure storage, and enter the actual receipt"
                        + " time.");
        }
        if (receivedAt.isAfter(LocalDateTime.now()) || receivedAt.toLocalDate().isBefore(found)) {
            throw ApiException.badRequest(
                    "Receipt cannot be before the found date or in the future.");
        }
        return receivedAt.truncatedTo(ChronoUnit.MINUTES);
    }

    public static LocalDateTime handover(
            Boolean confirmed, LocalDateTime collectedAt, LocalDateTime receivedAt) {
        if (!Boolean.TRUE.equals(confirmed)) {
            throw ApiException.badRequest("Record a return only after the physical handover.");
        }
        if (collectedAt.isAfter(LocalDateTime.now())
                || collectedAt.isBefore(receivedAt.truncatedTo(ChronoUnit.MINUTES))) {
            throw ApiException.badRequest("Collection must be between the receipt time and now.");
        }
        return collectedAt;
    }

    public static void dates(String from, String to) {
        LocalDate start = from == null || from.isBlank() ? null : LocalDate.parse(from);
        LocalDate end = to == null || to.isBlank() ? null : LocalDate.parse(to);
        if (start != null && end != null && end.isBefore(start))
            throw ApiException.badRequest("The end date must not precede the start date.");
    }

    public static void password(String value) {
        if (value == null
                || value.isBlank()
                || value.length() < 12
                || value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest(
                    "Use at least 12 characters and at most 72 UTF-8 bytes for your password.");
        }
    }
}
