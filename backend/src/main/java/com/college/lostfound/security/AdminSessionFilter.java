package com.college.lostfound.security;

import com.college.lostfound.service.AuthService;
import com.college.lostfound.service.StudentAuthService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;

import lombok.RequiredArgsConstructor;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Resolve random session identifiers for separate administrator and student sessions,
 * and enforce login-first routing for unauthenticated browser requests.
 */
@RequiredArgsConstructor
public class AdminSessionFilter extends OncePerRequestFilter {
    private static final List<String> SHARED_PAGES =
            List.of(
                    "/index.html",
                    "/found-items.html",
                    "/item-details.html",
                    "/submit-found-item.html");

    private final AuthService auth;
    private final StudentAuthService studentAuth;
    private final String adminCookieName;
    private final String studentCookieName;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        boolean readOnly = List.of("GET", "HEAD", "OPTIONS").contains(request.getMethod());
        if (!readOnly && "cross-site".equals(request.getHeader("Sec-Fetch-Site"))) {
            error(response, 403, "This action must be performed from the campus website.");
            return;
        }

        boolean adminApi =
                path.startsWith("/api/admin/")
                        && !path.equals("/api/admin/auth/login")
                        && !path.equals("/api/admin/auth/verify");
        boolean adminPortal = path.startsWith("/admin/");
        boolean studentApi =
                path.startsWith("/api/student/") && !path.equals("/api/student/auth/login");
        boolean studentPortal = path.startsWith("/student/");
        boolean sharedPortal = SHARED_PAGES.contains(path);
        boolean sharedApi =
                (path.startsWith("/api/public/")
                                && !path.equals("/api/public/csrf")
                                && !path.equals("/api/public/branding"))
                        || path.startsWith("/api/media/");

        if (adminApi || adminPortal) {
            Long adminId = resolveCookie(request, adminCookieName, auth::resolveAdminId);
            if (adminId != null) {
                setAuth(adminId, "ROLE_ADMIN");
            } else {
                Long studentId =
                        resolveCookie(request, studentCookieName, studentAuth::resolveStudentId);
                if (studentId != null) {
                    if (adminPortal) {
                        response.setStatus(HttpServletResponse.SC_FOUND);
                        response.setHeader("Location", "/student/dashboard.html?denied=1");
                        return;
                    }
                    // Let Spring Security return 403 Forbidden for a student calling admin APIs.
                    setAuth(studentId, "ROLE_STUDENT");
                } else if (adminPortal) {
                    response.setStatus(HttpServletResponse.SC_FOUND);
                    response.setHeader("Location", "/admin-login.html?expired=1");
                    return;
                } else {
                    error(response, 401, "Authentication required.");
                    return;
                }
            }
        } else if (studentApi || studentPortal) {
            Long studentId =
                    resolveCookie(request, studentCookieName, studentAuth::resolveStudentId);
            if (studentId != null) {
                setAuth(studentId, "ROLE_STUDENT");
            } else if (studentPortal) {
                response.setStatus(HttpServletResponse.SC_FOUND);
                response.setHeader("Location", "/login.html?expired=1");
                return;
            } else {
                error(response, 401, "Student authentication required.");
                return;
            }
        } else if (sharedPortal || sharedApi) {
            Long adminId = resolveCookie(request, adminCookieName, auth::resolveAdminId);
            if (adminId != null) {
                setAuth(adminId, "ROLE_ADMIN");
            } else {
                Long studentId =
                        resolveCookie(request, studentCookieName, studentAuth::resolveStudentId);
                if (studentId != null) {
                    setAuth(studentId, "ROLE_STUDENT");
                } else if (sharedPortal) {
                    response.setStatus(HttpServletResponse.SC_FOUND);
                    response.setHeader("Location", "/login.html");
                    return;
                } else {
                    error(response, 401, "Authentication required.");
                    return;
                }
            }
        }

        chain.doFilter(request, response);
    }

    private Long resolveCookie(
            HttpServletRequest request,
            String cookieName,
            java.util.function.Function<String, Long> resolver) {
        if (request.getCookies() == null) return null;
        for (Cookie cookie : request.getCookies()) {
            if (cookieName.equals(cookie.getName())
                    && cookie.getValue() != null
                    && cookie.getValue().matches("[a-f0-9]{64}")) {
                return resolver.apply(cookie.getValue());
            }
        }
        return null;
    }

    private void setAuth(Long principalId, String role) {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                                principalId, null, List.of(new SimpleGrantedAuthority(role))));
    }

    public static void error(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
