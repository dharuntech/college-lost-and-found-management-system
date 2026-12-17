package com.college.lostfound.config;

import com.college.lostfound.security.AdminSessionFilter;
import com.college.lostfound.service.AuthService;
import com.college.lostfound.service.StudentAuthService;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain filterChain(
            HttpSecurity http,
            AuthService authService,
            StudentAuthService studentAuthService,
            @Value("${app.admin.session-cookie}") String adminCookieName,
            @Value("${app.student.session-cookie}") String studentCookieName,
            @Value("${app.secure-cookies}") boolean secureCookies)
            throws Exception {
        CookieCsrfTokenRepository csrfTokens = new CookieCsrfTokenRepository();
        csrfTokens.setCookieCustomizer(
                cookie -> {
                    cookie.httpOnly(true).path("/").sameSite("Lax");
                    if (secureCookies) cookie.secure(true);
                });
        return http.sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
                .headers(
                        headers ->
                                headers.contentSecurityPolicy(
                                        policy ->
                                                policy.policyDirectives(
                                                        "default-src 'self'; script-src 'self';"
                                                            + " style-src 'self' 'unsafe-inline';"
                                                            + " img-src 'self' blob: data:;"
                                                            + " object-src 'none'; base-uri 'self';"
                                                            + " form-action 'self'")))
                .authorizeHttpRequests(
                        auth ->
                                auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers(
                                                "/api/admin/auth/login",
                                                "/api/admin/auth/verify",
                                                "/api/student/auth/login",
                                                "/api/public/csrf",
                                                "/api/public/branding",
                                                "/api/health")
                                        .permitAll()
                                        .requestMatchers("/api/admin/**", "/admin/**")
                                        .hasRole("ADMIN")
                                        .requestMatchers("/api/student/**", "/student/**")
                                        .hasRole("STUDENT")
                                        .requestMatchers(
                                                "/api/public/**",
                                                "/api/media/**",
                                                "/index.html",
                                                "/found-items.html",
                                                "/item-details.html",
                                                "/submit-found-item.html")
                                        .hasAnyRole("STUDENT", "ADMIN")
                                        .requestMatchers(
                                                "/",
                                                "/login.html",
                                                "/admin-login.html",
                                                "/assets/**",
                                                "/favicon.ico")
                                        .permitAll()
                                        .anyRequest()
                                        .denyAll())
                .exceptionHandling(
                        handler ->
                                handler.authenticationEntryPoint(
                                                (req, res, ex) ->
                                                        AdminSessionFilter.error(
                                                                res,
                                                                401,
                                                                "Authentication required."))
                                        .accessDeniedHandler(
                                                (req, res, ex) ->
                                                        AdminSessionFilter.error(
                                                                res,
                                                                403,
                                                                "Request not authorized. Refresh"
                                                                    + " the page and try again.")))
                .addFilterBefore(
                        new AdminSessionFilter(
                                authService,
                                studentAuthService,
                                adminCookieName,
                                studentCookieName),
                        CsrfFilter.class)
                .build();
    }
}
