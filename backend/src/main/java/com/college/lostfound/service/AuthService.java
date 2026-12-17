package com.college.lostfound.service;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.Requests;
import com.college.lostfound.entity.AdminProfile;
import com.college.lostfound.entity.AdminSession;
import com.college.lostfound.entity.AdminUser;
import com.college.lostfound.enums.AdminRole;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.AdminProfileRepository;
import com.college.lostfound.repository.AdminSessionRepository;
import com.college.lostfound.repository.AdminUserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
public class AuthService {

    private final AdminUserRepository adminUsers;
    private final AdminProfileRepository adminProfiles;
    private final AdminSessionRepository sessions;
    private final ActivityLogService activityLogs;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;
    private final Rules rules;
    private final String unusedHash;

    @Value("${app.session.ttl-hours:12}")
    private long sessionTtlHours;

    public AuthService(
            AdminUserRepository adminUsers,
            AdminProfileRepository adminProfiles,
            AdminSessionRepository sessions,
            ActivityLogService activityLogs,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbc,
            Rules rules) {
        this.adminUsers = adminUsers;
        this.adminProfiles = adminProfiles;
        this.sessions = sessions;
        this.activityLogs = activityLogs;
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
        this.rules = rules;
        this.unusedHash = passwordEncoder.encode(randomToken());
    }

    public record SessionResult(
            String token, LocalDateTime expiresAt, AdminViews.ProfileView profile) {}

    @Transactional(readOnly = true)
    public void verifyAdminAccount(String fullNameRaw, String emailRaw) {
        String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase();
        String fullName = fullNameRaw == null ? "" : fullNameRaw.trim();
        AdminUser user = adminUsers.findByEmailIgnoreCase(email).orElse(null);
        if (user == null
                || !Boolean.TRUE.equals(user.getActive())
                || (user.getRole() != AdminRole.ADMIN && user.getRole() != AdminRole.SUPER_ADMIN)
                || !user.getFullName().trim().equalsIgnoreCase(fullName)) {
            throw ApiException.unauthorized(
                    "No active administrator account matches that name and email.");
        }
    }

    @Transactional
    public SessionResult login(String fullNameRaw, String emailRaw, String password) {
        String fullName = fullNameRaw == null ? "" : fullNameRaw.trim();
        String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase();
        AdminUser user = adminUsers.findByEmailIgnoreCase(email).orElse(null);
        boolean hasPassword = user != null && user.getPasswordHash().startsWith("$2");
        boolean passwordMatches =
                password != null
                        && password.getBytes(StandardCharsets.UTF_8).length <= 72
                        && passwordEncoder.matches(
                                password, hasPassword ? user.getPasswordHash() : unusedHash);
        boolean nameMatches =
                user != null
                        && user.getFullName() != null
                        && user.getFullName().trim().equalsIgnoreCase(fullName);
        boolean roleAllowed =
                user != null
                        && (user.getRole() == AdminRole.ADMIN
                                || user.getRole() == AdminRole.SUPER_ADMIN);
        boolean active = user != null && Boolean.TRUE.equals(user.getActive());
        boolean hasProfile =
                user != null && adminProfiles.findByAdminUserId(user.getId()).isPresent();

        if (!hasPassword
                || !passwordMatches
                || !nameMatches
                || !active
                || !roleAllowed
                || !hasProfile) {
            throw ApiException.unauthorized(
                    "Invalid administrator credentials. Please check your details.");
        }
        jdbc.update("DELETE FROM admin_sessions WHERE expires_at < ?", LocalDateTime.now());
        String token = randomToken();
        AdminSession session = new AdminSession();
        session.setTokenHash(sha256(token));
        session.setAdminUserId(user.getId());
        session.setExpiresAt(LocalDateTime.now().plusHours(sessionTtlHours));
        sessions.saveAndFlush(session);
        activityLogs.log(
                user.getId(),
                "ADMIN_LOGIN",
                "ADMIN_USER",
                user.getId(),
                user.getFullName() + " signed in to the administrative portal.");
        return new SessionResult(token, session.getExpiresAt(), profile(user.getId()));
    }

    @Transactional
    public void logout(String token, Long id) {
        if (token != null && !token.isBlank()) {
            sessions.deleteByTokenHash(sha256(token));
            activityLogs.log(
                    id,
                    "ADMIN_LOGOUT",
                    "ADMIN_USER",
                    id,
                    "Signed out of the administrative portal.");
        }
    }

    @Transactional(readOnly = true)
    public Long resolveAdminId(String token) {
        AdminSession session = sessions.findByTokenHash(sha256(token)).orElse(null);
        if (session == null
                || session.getExpiresAt() == null
                || session.getExpiresAt().isBefore(LocalDateTime.now())) {
            return null;
        }
        AdminUser user = adminUsers.findById(session.getAdminUserId()).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getActive())) {
            return null;
        }
        if (user.getRole() != AdminRole.ADMIN && user.getRole() != AdminRole.SUPER_ADMIN) {
            return null;
        }
        return user.getId();
    }

    @Transactional(readOnly = true)
    public AdminViews.ProfileView profile(Long adminId) {
        String sql =
                "SELECT u.id AS id, CONCAT('ADMIN-', LPAD(u.id, 4, '0')) AS admin_code,"
                    + " u.full_name, u.email, u.role, u.active, COALESCE(p.department, '') AS"
                    + " department, COALESCE(p.designation, '') AS designation,"
                    + " COALESCE(p.phone_number, '') AS phone_number, COALESCE(p.official_email,"
                    + " '') AS official_email, COALESCE(p.building, '') AS building,"
                    + " COALESCE(p.floor, '') AS floor, COALESCE(p.cabin_number, '') AS"
                    + " cabin_number, COALESCE(p.office_hours, '') AS office_hours,"
                    + " COALESCE(p.public_contact_enabled, 1) AS public_contact_enabled FROM"
                    + " admin_users u LEFT JOIN admin_profiles p ON p.admin_user_id = u.id WHERE"
                    + " u.id = ?";
        AdminViews.ProfileView view =
                jdbc
                        .query(
                                sql,
                                new BeanPropertyRowMapper<>(AdminViews.ProfileView.class),
                                adminId)
                        .stream()
                        .findFirst()
                        .orElse(null);
        if (view == null) {
            throw ApiException.notFound("Administrator account not found.");
        }
        return view;
    }

    @Transactional
    public AdminViews.ProfileView updateProfile(
            Long adminId, Requests.ProfileUpdateRequest request, String token) {
        AdminUser user =
                adminUsers
                        .lockById(adminId)
                        .orElseThrow(
                                () -> ApiException.notFound("Administrator account not found."));
        String email = request.email().trim().toLowerCase();
        adminUsers
                .findByEmailIgnoreCase(email)
                .ifPresent(
                        other -> {
                            if (!other.getId().equals(adminId)) {
                                throw ApiException.conflict(
                                        "That email address is already used by another"
                                            + " administrator.");
                            }
                        });

        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            Rules.password(request.newPassword());
            if (request.currentPassword() == null
                    || !passwordEncoder.matches(
                            request.currentPassword(), user.getPasswordHash())) {
                throw ApiException.badRequest("The current password is incorrect.");
            }
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
            jdbc.update(
                    "DELETE FROM admin_sessions WHERE admin_user_id=? AND token_hash<>?",
                    adminId,
                    sha256(token));
            activityLogs.log(
                    adminId,
                    "PASSWORD_CHANGED",
                    "ADMIN_USER",
                    adminId,
                    "Administrator changed their password.");
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        adminUsers.saveAndFlush(user);

        AdminProfile profile =
                adminProfiles
                        .findByAdminUserId(adminId)
                        .orElseGet(
                                () -> {
                                    AdminProfile created = new AdminProfile();
                                    created.setAdminUserId(adminId);
                                    return created;
                                });
        profile.setDepartment(nullToEmpty(request.department()));
        profile.setDesignation(nullToEmpty(request.designation()));
        profile.setPhoneNumber(nullToEmpty(request.phoneNumber()));
        if (request.officialEmail() != null)
            profile.setOfficialEmail(nullToEmpty(request.officialEmail()));
        profile.setBuilding(nullToEmpty(request.building()));
        profile.setFloor(nullToEmpty(request.floor()));
        profile.setCabinNumber(nullToEmpty(request.cabinNumber()));
        profile.setOfficeHours(nullToEmpty(request.officeHours()));
        if (request.publicContactEnabled() != null)
            profile.setPublicContactEnabled(request.publicContactEnabled());
        if (!Boolean.TRUE.equals(profile.getPublicContactEnabled()))
            rules.requireUnassigned(adminId);
        rules.validateProfile(profile);
        adminProfiles.saveAndFlush(profile);

        activityLogs.log(
                adminId,
                "ADMIN_PROFILE_UPDATED",
                "ADMIN_USER",
                adminId,
                "Administrator updated their own profile.");
        return profile(adminId);
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available.", ex);
        }
    }

    public static String randomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
