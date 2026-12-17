package com.college.lostfound.config;

import com.college.lostfound.entity.*;
import com.college.lostfound.enums.AdminRole;
import com.college.lostfound.repository.*;
import com.college.lostfound.service.Rules;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** First run only. A missing or invalid operator-provided password fails closed. */
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {
    private final AdminUserRepository users;
    private final AdminProfileRepository profiles;
    private final ItemCategoryRepository categories;
    private final PasswordEncoder encoder;
    private final JdbcTemplate jdbc;

    @Value("${app.bootstrap.admin-email}")
    private String email;

    @Value("${app.bootstrap.admin-password}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (categories.count() == 0) {
            for (String name :
                    List.of(
                            "Electronics",
                            "Watches",
                            "Mobile Accessories",
                            "Bags",
                            "Books",
                            "Stationery",
                            "ID Cards",
                            "Documents",
                            "Clothing",
                            "Keys",
                            "Accessories",
                            "Other")) {
                ItemCategory category = new ItemCategory();
                category.setCategoryName(name);
                category.setDescription("");
                categories.save(category);
            }
        }
        for (String[] entry :
                List.of(
                        new String[] {"siteName", "Campus Lost & Found"},
                        new String[] {"collegeName", "Campus services"},
                        new String[] {"supportEmail", ""},
                        new String[] {"defaultOfficeHours", ""},
                        new String[] {"maxImageSizeMb", "5"},
                        new String[] {"maxImagesPerSubmission", "5"},
                        new String[] {
                            "publicNotice", "Contact the listed administrator for in-person pickup."
                        })) {
            jdbc.update(
                    "INSERT IGNORE INTO app_settings(setting_key,setting_value) VALUES (?,?)",
                    entry[0],
                    entry[1]);
        }
        boolean empty = users.count() == 0;
        AdminUser user = empty ? new AdminUser() : users.lockById(1L).orElse(null);
        if (!empty && (user == null || !"!initialize".equals(user.getPasswordHash()))) return;
        if (!email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
                || email.length() > 190
                || password.isBlank()) {
            throw new IllegalStateException(
                    "First start requires SEED_ADMIN_EMAIL and SEED_ADMIN_PASSWORD (12–72"
                        + " characters).");
        }
        Rules.password(password);
        user.setPasswordHash(encoder.encode(password));
        user.setEmail(email.trim().toLowerCase(Locale.ROOT));
        user.setRole(AdminRole.ADMIN);
        if (empty) user.setFullName("Campus Administrator");
        users.saveAndFlush(user);
        if (empty) {
            // Do not list a custodian until the real office and official phone are known.
            AdminProfile profile = new AdminProfile();
            profile.setAdminUserId(user.getId());
            profile.setDepartment("Administration");
            profile.setDesignation("Administrator");
            profile.setPhoneNumber("");
            profile.setOfficialEmail("");
            profile.setBuilding("");
            profile.setFloor("");
            profile.setCabinNumber("");
            profile.setOfficeHours("");
            profile.setPublicContactEnabled(false);
            profiles.save(profile);
        }
    }
}
