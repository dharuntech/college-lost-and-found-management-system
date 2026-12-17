package com.college.lostfound.service;

import com.college.lostfound.dto.Requests;
import com.college.lostfound.entity.StudentSession;
import com.college.lostfound.entity.StudentUser;
import com.college.lostfound.enums.StudentStatus;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.StudentSessionRepository;
import com.college.lostfound.repository.StudentUserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StudentAuthService {

    private final StudentUserRepository studentUsers;
    private final StudentSessionRepository studentSessions;
    private final ItemCodeService itemCodes;
    private final ActivityLogService activityLogs;
    private final JdbcTemplate jdbc;

    @Value("${app.session.ttl-hours:12}")
    private long sessionTtlHours;

    @Value("${app.student.otp-required:false}")
    private boolean otpRequired;

    public record StudentProfileView(
            Long id,
            String studentReference,
            String fullName,
            String email,
            String department,
            String registerNumber,
            String accountStatus,
            boolean emailVerified,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime lastLoginAt) {}

    public record StudentSessionResult(
            String token, LocalDateTime expiresAt, StudentProfileView profile) {}

    @Transactional
    public StudentSessionResult login(String fullNameRaw, String emailRaw) {
        String fullName = fullNameRaw == null ? "" : fullNameRaw.trim();
        String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (fullName.isEmpty() || email.isEmpty()) {
            throw ApiException.badRequest("Full name and student email are required.");
        }
        LocalDateTime now = LocalDateTime.now();
        StudentUser student = studentUsers.findByEmailIgnoreCase(email).orElse(null);
        boolean isNew = (student == null);
        if (isNew) {
            student = new StudentUser();
            student.setStudentReference(itemCodes.nextStudentReference());
            student.setFullName(fullName);
            student.setEmail(email);
            student.setDepartment("");
            student.setRegisterNumber("");
            student.setAccountStatus(StudentStatus.ACTIVE);
            student.setEmailVerified(Boolean.FALSE);
            student.setLastLoginAt(now);
            student = studentUsers.saveAndFlush(student);
        } else {
            if (student.getAccountStatus() != StudentStatus.ACTIVE) {
                throw ApiException.forbidden(
                        "This student account is currently "
                                + student.getAccountStatus().name().toLowerCase(Locale.ROOT)
                                + ".");
            }
            student.setLastLoginAt(now);
            student = studentUsers.saveAndFlush(student);
        }
        jdbc.update("DELETE FROM student_sessions WHERE expires_at < ?", now);
        String token = AuthService.randomToken();
        StudentSession session = new StudentSession();
        session.setTokenHash(AuthService.sha256(token));
        session.setStudentUserId(student.getId());
        session.setExpiresAt(now.plusHours(sessionTtlHours));
        studentSessions.saveAndFlush(session);
        activityLogs.log(
                null,
                isNew ? "STUDENT_REGISTERED_LOGIN" : "STUDENT_LOGIN",
                "STUDENT_USER",
                student.getId(),
                student.getStudentReference() + " signed in to the student portal.");
        return new StudentSessionResult(token, session.getExpiresAt(), toView(student));
    }

    @Transactional(readOnly = true)
    public Long resolveStudentId(String token) {
        StudentSession session =
                studentSessions.findByTokenHash(AuthService.sha256(token)).orElse(null);
        if (session == null
                || session.getExpiresAt() == null
                || session.getExpiresAt().isBefore(LocalDateTime.now())) {
            return null;
        }
        StudentUser student = studentUsers.findById(session.getStudentUserId()).orElse(null);
        if (student == null || student.getAccountStatus() != StudentStatus.ACTIVE) {
            return null;
        }
        return student.getId();
    }

    @Transactional
    public void logout(String token, Long studentId) {
        if (token != null && !token.isBlank()) {
            studentSessions.deleteByTokenHash(AuthService.sha256(token));
            activityLogs.log(
                    null,
                    "STUDENT_LOGOUT",
                    "STUDENT_USER",
                    studentId,
                    "Student signed out of the portal.");
        }
    }

    @Transactional(readOnly = true)
    public StudentProfileView profile(Long studentId) {
        StudentUser student =
                studentUsers
                        .findById(studentId)
                        .orElseThrow(() -> ApiException.notFound("Student profile not found."));
        return toView(student);
    }

    @Transactional
    public StudentProfileView updateProfile(
            Long studentId, Requests.StudentProfileUpdateRequest request) {
        StudentUser student =
                studentUsers
                        .findById(studentId)
                        .orElseThrow(() -> ApiException.notFound("Student profile not found."));
        student.setFullName(request.fullName().trim());
        student.setDepartment(
                request.department() == null ? "" : request.department().trim());
        student.setRegisterNumber(
                request.registerNumber() == null ? "" : request.registerNumber().trim());
        student = studentUsers.saveAndFlush(student);
        activityLogs.log(
                null,
                "STUDENT_PROFILE_UPDATED",
                "STUDENT_USER",
                student.getId(),
                student.getStudentReference() + " updated profile details.");
        return toView(student);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listSubmissions(Long studentId) {
        String sql =
                "SELECT s.id, s.submission_reference AS submissionReference, s.item_name AS"
                    + " itemName, c.category_name AS categoryName, s.found_location AS"
                    + " foundLocation, s.found_date AS foundDate, s.submission_status AS"
                    + " submissionStatus, s.submitted_at AS submittedAt, u.full_name AS"
                    + " selectedAdminName, COALESCE(fi.item_code, '') AS itemCode FROM"
                    + " found_item_submissions s JOIN item_categories c ON c.id = s.category_id"
                    + " JOIN admin_users u ON u.id = s.selected_admin_id LEFT JOIN found_items fi"
                    + " ON fi.source_submission_id = s.id WHERE s.student_user_id = ? ORDER BY"
                    + " s.submitted_at DESC";
        return jdbc.query(
                sql,
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("submissionReference", rs.getString("submissionReference"));
                    row.put("itemName", rs.getString("itemName"));
                    row.put("categoryName", rs.getString("categoryName"));
                    row.put("foundLocation", rs.getString("foundLocation"));
                    row.put("foundDate", rs.getDate("foundDate").toLocalDate());
                    row.put("submissionStatus", rs.getString("submissionStatus"));
                    row.put("submittedAt", rs.getTimestamp("submittedAt").toLocalDateTime());
                    row.put("selectedAdminName", rs.getString("selectedAdminName"));
                    row.put("itemCode", rs.getString("itemCode"));
                    return row;
                },
                studentId);
    }

    public boolean isOtpRequired() {
        return otpRequired;
    }

    private static StudentProfileView toView(StudentUser student) {
        return new StudentProfileView(
                student.getId(),
                student.getStudentReference(),
                student.getFullName(),
                student.getEmail(),
                student.getDepartment() == null ? "" : student.getDepartment(),
                student.getRegisterNumber() == null ? "" : student.getRegisterNumber(),
                student.getAccountStatus().name(),
                Boolean.TRUE.equals(student.getEmailVerified()),
                student.getCreatedAt(),
                student.getUpdatedAt(),
                student.getLastLoginAt());
    }
}
