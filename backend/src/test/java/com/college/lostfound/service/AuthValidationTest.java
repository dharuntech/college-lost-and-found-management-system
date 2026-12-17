package com.college.lostfound.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.college.lostfound.entity.AdminProfile;
import com.college.lostfound.entity.AdminSession;
import com.college.lostfound.entity.AdminUser;
import com.college.lostfound.enums.AdminRole;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.AdminProfileRepository;
import com.college.lostfound.repository.AdminSessionRepository;
import com.college.lostfound.repository.AdminUserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

class AuthValidationTest {

    private AdminUserRepository adminUsers;
    private AdminProfileRepository adminProfiles;
    private AdminSessionRepository sessions;
    private ActivityLogService activityLogs;
    private PasswordEncoder encoder;
    private JdbcTemplate jdbc;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        adminUsers = mock(AdminUserRepository.class);
        adminProfiles = mock(AdminProfileRepository.class);
        sessions = mock(AdminSessionRepository.class);
        activityLogs = mock(ActivityLogService.class);
        encoder = new BCryptPasswordEncoder();
        jdbc = mock(JdbcTemplate.class);
        authService =
                new AuthService(
                        adminUsers,
                        adminProfiles,
                        sessions,
                        activityLogs,
                        encoder,
                        jdbc,
                        mock(Rules.class));
    }

    private AdminUser admin(String name, String email, String rawPw, AdminRole role, boolean active) {
        AdminUser u = new AdminUser();
        u.setId(1L);
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(rawPw));
        u.setRole(role);
        u.setActive(active);
        return u;
    }

    @Test
    @SuppressWarnings("unchecked")
    void validAdminCredentialsSucceed() {
        AdminUser u = admin("Muthu Krishnan", "admin@campus.edu", "ValidPass1234", AdminRole.ADMIN, true);
        when(adminUsers.findByEmailIgnoreCase("admin@campus.edu")).thenReturn(Optional.of(u));
        when(adminProfiles.findByAdminUserId(1L)).thenReturn(Optional.of(new AdminProfile()));
        when(sessions.saveAndFlush(any(AdminSession.class))).thenAnswer(inv -> inv.getArgument(0));
        var view = new com.college.lostfound.dto.AdminViews.ProfileView();
        view.setId(1L);
        view.setFullName("Muthu Krishnan");
        view.setEmail("admin@campus.edu");
        view.setRole("ADMIN");
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L))).thenReturn(List.of(view));

        var result = authService.login("muthu krishnan", "ADMIN@campus.edu", "ValidPass1234");
        assertNotNull(result.token());
        assertEquals("admin@campus.edu", result.profile().getEmail());
    }

    @Test
    void wrongEmailRejectedWithGenericMessage() {
        when(adminUsers.findByEmailIgnoreCase("wrong@campus.edu")).thenReturn(Optional.empty());
        ApiException ex =
                assertThrows(
                        ApiException.class,
                        () -> authService.login("Muthu Krishnan", "wrong@campus.edu", "ValidPass1234"));
        assertEquals("Invalid administrator credentials. Please check your details.", ex.getMessage());
    }

    @Test
    void wrongNameRejectedWithGenericMessage() {
        AdminUser u = admin("Muthu Krishnan", "admin@campus.edu", "ValidPass1234", AdminRole.ADMIN, true);
        when(adminUsers.findByEmailIgnoreCase("admin@campus.edu")).thenReturn(Optional.of(u));
        when(adminProfiles.findByAdminUserId(1L)).thenReturn(Optional.of(new AdminProfile()));

        ApiException ex =
                assertThrows(
                        ApiException.class,
                        () -> authService.login("Other Person", "admin@campus.edu", "ValidPass1234"));
        assertEquals("Invalid administrator credentials. Please check your details.", ex.getMessage());
    }

    @Test
    void wrongPasswordRejectedWithGenericMessage() {
        AdminUser u = admin("Muthu Krishnan", "admin@campus.edu", "ValidPass1234", AdminRole.ADMIN, true);
        when(adminUsers.findByEmailIgnoreCase("admin@campus.edu")).thenReturn(Optional.of(u));
        when(adminProfiles.findByAdminUserId(1L)).thenReturn(Optional.of(new AdminProfile()));

        ApiException ex =
                assertThrows(
                        ApiException.class,
                        () -> authService.login("Muthu Krishnan", "admin@campus.edu", "WrongPass9999"));
        assertEquals("Invalid administrator credentials. Please check your details.", ex.getMessage());
    }

    @Test
    void inactiveAdminRejectedWithGenericMessage() {
        AdminUser u = admin("Muthu Krishnan", "admin@campus.edu", "ValidPass1234", AdminRole.ADMIN, false);
        when(adminUsers.findByEmailIgnoreCase("admin@campus.edu")).thenReturn(Optional.of(u));
        when(adminProfiles.findByAdminUserId(1L)).thenReturn(Optional.of(new AdminProfile()));

        ApiException ex =
                assertThrows(
                        ApiException.class,
                        () -> authService.login("Muthu Krishnan", "admin@campus.edu", "ValidPass1234"));
        assertEquals("Invalid administrator credentials. Please check your details.", ex.getMessage());
    }

    @Test
    void facultyRoleRejectedWithGenericMessage() {
        AdminUser u = admin("Faculty Contact", "faculty@campus.edu", "ValidPass1234", AdminRole.FACULTY, true);
        when(adminUsers.findByEmailIgnoreCase("faculty@campus.edu")).thenReturn(Optional.of(u));
        when(adminProfiles.findByAdminUserId(1L)).thenReturn(Optional.of(new AdminProfile()));

        ApiException ex =
                assertThrows(
                        ApiException.class,
                        () -> authService.login("Faculty Contact", "faculty@campus.edu", "ValidPass1234"));
        assertEquals("Invalid administrator credentials. Please check your details.", ex.getMessage());
    }
}
