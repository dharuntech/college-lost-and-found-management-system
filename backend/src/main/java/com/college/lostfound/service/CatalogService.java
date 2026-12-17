package com.college.lostfound.service;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.Requests;
import com.college.lostfound.entity.AdminProfile;
import com.college.lostfound.entity.AdminUser;
import com.college.lostfound.entity.ItemCategory;
import com.college.lostfound.entity.StorageLocation;
import com.college.lostfound.enums.AdminRole;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.AdminProfileRepository;
import com.college.lostfound.repository.AdminSessionRepository;
import com.college.lostfound.repository.AdminUserRepository;
import com.college.lostfound.repository.ItemCategoryRepository;
import com.college.lostfound.repository.StorageLocationRepository;

import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Storage locations, administrator directory, categories and application settings. */
@Service
@lombok.RequiredArgsConstructor
public class CatalogService {

    private final JdbcTemplate jdbc;
    private final StorageLocationRepository storageLocations;
    private final AdminUserRepository adminUsers;
    private final AdminProfileRepository adminProfiles;
    private final AdminSessionRepository adminSessions;
    private final ItemCategoryRepository categories;
    private final ItemCodeService itemCodes;
    private final ActivityLogService activityLogs;
    private final PasswordEncoder passwordEncoder;

    private final Rules rules;

    /* ------------------------------------------------------------ storage */
    @Transactional(readOnly = true)
    public List<AdminViews.StorageView> listStorage(String search, String active) {
        StringBuilder sql =
                new StringBuilder(
                        "SELECT l.id, l.location_code, l.building, l.floor, l.room, l.cabinet,"
                            + " l.shelf, l.locker, l.box, l.description, l.active, l.created_at,"
                            + " (SELECT COUNT(*) FROM found_items i WHERE i.storage_location_id ="
                            + " l.id AND i.status IN ('RECEIVED','AVAILABLE','ARCHIVED')) AS"
                            + " item_count FROM storage_locations l WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(
                    " AND (l.location_code LIKE ? OR l.building LIKE ? OR l.room LIKE ? OR"
                        + " l.cabinet LIKE ?)");
            String like = "%" + search.trim() + "%";
            for (int i = 0; i < 4; i++) {
                args.add(like);
            }
        }
        if ("true".equals(active) || "false".equals(active)) {
            sql.append(" AND l.active = ?");
            args.add("true".equals(active) ? 1 : 0);
        }
        sql.append(" ORDER BY l.location_code");
        return jdbc.query(
                sql.toString(),
                new BeanPropertyRowMapper<>(AdminViews.StorageView.class),
                args.toArray());
    }

    @Transactional(readOnly = true)
    public AdminViews.StorageDetail getStorage(String idOrCode) {
        List<AdminViews.StorageView> rows =
                idOrCode != null && idOrCode.matches("\\d+")
                        ? jdbc.query(
                                "SELECT l.id, l.location_code, l.building, l.floor, l.room,"
                                    + " l.cabinet, l.shelf, l.locker, l.box, l.description,"
                                    + " l.active, l.created_at FROM storage_locations l WHERE l.id"
                                    + " = ?",
                                new BeanPropertyRowMapper<>(AdminViews.StorageView.class),
                                Long.parseLong(idOrCode))
                        : jdbc.query(
                                "SELECT l.id, l.location_code, l.building, l.floor, l.room,"
                                    + " l.cabinet, l.shelf, l.locker, l.box, l.description,"
                                    + " l.active, l.created_at FROM storage_locations l WHERE"
                                    + " l.location_code = ?",
                                new BeanPropertyRowMapper<>(AdminViews.StorageView.class),
                                idOrCode == null ? "" : idOrCode.trim().toUpperCase());
        if (rows.isEmpty()) {
            throw ApiException.notFound("Storage location not found.");
        }
        AdminViews.StorageView row = rows.get(0);
        AdminViews.StorageDetail detail = new AdminViews.StorageDetail();
        detail.setId(row.getId());
        detail.setLocationCode(row.getLocationCode());
        detail.setBuilding(row.getBuilding());
        detail.setFloor(row.getFloor());
        detail.setRoom(row.getRoom());
        detail.setCabinet(row.getCabinet());
        detail.setShelf(row.getShelf());
        detail.setLocker(row.getLocker());
        detail.setBox(row.getBox());
        detail.setDescription(row.getDescription());
        detail.setActive(row.getActive());
        detail.setCreatedAt(row.getCreatedAt());
        detail.setItems(
                jdbc.query(
                        "SELECT i.id, i.item_code, i.item_name, i.status, DATE_FORMAT(i.found_date,"
                            + " '%Y-%m-%d') AS found_date, u.full_name AS admin_name,"
                            + " c.category_name FROM found_items i JOIN admin_users u ON u.id ="
                            + " i.responsible_admin_id JOIN item_categories c ON c.id ="
                            + " i.category_id WHERE i.storage_location_id = ? AND"
                            + " i.status<>'RETURNED' ORDER BY i.item_code",
                        new BeanPropertyRowMapper<>(AdminViews.StorageItemView.class),
                        row.getId()));
        detail.setHistory(
                jdbc.query(
                        "SELECT cl.id, cl.action_type, cl.description, cl.event_timestamp, "
                                + "u.full_name AS performed_by, i.item_code FROM custody_logs cl "
                                + "JOIN admin_users u ON u.id = cl.performed_by_admin_id "
                                + "JOIN found_items i ON i.id = cl.item_id "
                                + "WHERE cl.new_location_id = ? OR cl.previous_location_id = ? "
                                + "ORDER BY cl.event_timestamp DESC LIMIT 50",
                        new BeanPropertyRowMapper<>(AdminViews.StorageHistoryView.class),
                        row.getId(),
                        row.getId()));
        return detail;
    }

    @Transactional
    public AdminViews.StorageDetail createStorage(Long adminId, Requests.StorageRequest request) {
        String code = itemCodes.nextLocationCode();
        StorageLocation location = new StorageLocation();
        location.setLocationCode(code);
        location.setBuilding(request.building().trim());
        location.setFloor(PublicService.nvl(request.floor()).trim());
        location.setRoom(PublicService.nvl(request.room()).trim());
        location.setCabinet(PublicService.nvl(request.cabinet()).trim());
        location.setShelf(PublicService.nvl(request.shelf()).trim());
        location.setLocker(PublicService.nvl(request.locker()).trim());
        location.setBox(PublicService.nvl(request.box()).trim());
        location.setDescription(PublicService.nvl(request.description()).trim());
        location.setActive(Boolean.TRUE);
        storageLocations.saveAndFlush(location);
        activityLogs.log(
                adminId,
                "STORAGE_CREATED",
                "STORAGE_LOCATION",
                location.getId(),
                "Storage location " + code + " created.");
        return getStorage(String.valueOf(location.getId()));
    }

    @Transactional
    public AdminViews.StorageDetail updateStorage(
            Long adminId, Long id, Requests.StorageRequest request) {
        StorageLocation location =
                storageLocations
                        .lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Storage location not found."));
        String oldAddress = address(location);
        location.setBuilding(request.building().trim());
        location.setFloor(PublicService.nvl(request.floor()).trim());
        location.setRoom(PublicService.nvl(request.room()).trim());
        location.setCabinet(PublicService.nvl(request.cabinet()).trim());
        location.setShelf(PublicService.nvl(request.shelf()).trim());
        location.setLocker(PublicService.nvl(request.locker()).trim());
        location.setBox(PublicService.nvl(request.box()).trim());
        location.setDescription(PublicService.nvl(request.description()).trim());
        boolean active = request.active() == null || request.active();
        List<Long> assigned =
                jdbc.queryForList(
                        "SELECT id FROM found_items WHERE storage_location_id=? AND"
                            + " status<>'RETURNED' FOR UPDATE",
                        Long.class,
                        id);
        if (!active && !assigned.isEmpty())
            throw ApiException.conflict(
                    "Move the items stored here before deactivating this location.");
        location.setActive(active);
        storageLocations.saveAndFlush(location);
        if (!oldAddress.equals(address(location))) {
            for (Long itemId : assigned) {
                String change =
                        "Location "
                                + location.getLocationCode()
                                + " updated from "
                                + oldAddress
                                + " to "
                                + address(location)
                                + ".";
                jdbc.update(
                        "INSERT INTO"
                            + " custody_logs(item_id,performed_by_admin_id,action_type,previous_location_id,new_location_id,description,event_timestamp)"
                            + " VALUES(?,?,'STORAGE_UPDATED',?,?,?,?)",
                        itemId,
                        adminId,
                        id,
                        id,
                        change,
                        LocalDateTime.now());
                activityLogs.log(adminId, "STORAGE_UPDATED", "FOUND_ITEM", itemId, change);
            }
        }
        activityLogs.log(
                adminId,
                active ? "STORAGE_UPDATED" : "STORAGE_DEACTIVATED",
                "STORAGE_LOCATION",
                id,
                "Storage location "
                        + location.getLocationCode()
                        + " updated ("
                        + (active ? "active" : "inactive")
                        + ").");
        return getStorage(String.valueOf(id));
    }

    private String address(StorageLocation l) {
        return String.join(
                " / ",
                l.getBuilding(),
                l.getFloor(),
                l.getRoom(),
                l.getCabinet(),
                l.getShelf(),
                l.getLocker(),
                l.getBox());
    }

    /* ---------------------------------------------------------- directory */
    private static final String DIRECTORY_SELECT =
            "SELECT u.id AS id, CONCAT('ADMIN-', LPAD(u.id, 4, '0')) AS admin_code, u.full_name,"
                + " u.email, u.role, u.active, u.created_at, COALESCE(p.department, '') AS"
                + " department, COALESCE(p.designation, '') AS designation,"
                + " COALESCE(p.phone_number, '') AS phone_number, COALESCE(p.official_email, '') AS"
                + " official_email, COALESCE(p.building, '') AS building, COALESCE(p.floor, '') AS"
                + " floor, COALESCE(p.cabin_number, '') AS cabin_number, COALESCE(p.office_hours,"
                + " '') AS office_hours, COALESCE(p.public_contact_enabled, 0) AS"
                + " public_contact_enabled, (SELECT COUNT(*) FROM found_items i WHERE"
                + " i.responsible_admin_id = u.id AND i.status IN ('AVAILABLE','RECEIVED')) AS"
                + " item_count, (SELECT COUNT(*) FROM found_items i WHERE i.responsible_admin_id ="
                + " u.id AND i.status = 'AVAILABLE') AS available_count, (SELECT COUNT(*) FROM"
                + " found_item_submissions s WHERE s.selected_admin_id = u.id AND"
                + " s.submission_status = 'SUBMITTED') AS pending_count FROM admin_users u LEFT"
                + " JOIN admin_profiles p ON p.admin_user_id = u.id ";

    @Transactional(readOnly = true)
    public Map<String, Object> listDirectory(String search, String department) {
        StringBuilder sql = new StringBuilder(DIRECTORY_SELECT + "WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(
                    " AND (u.full_name LIKE ? OR u.email LIKE ? OR COALESCE(p.department, '') LIKE"
                        + " ?)");
            String like = "%" + search.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (department != null && !department.isBlank()) {
            sql.append(" AND COALESCE(p.department, '') LIKE ?");
            args.add("%" + department.trim() + "%");
        }
        sql.append(" ORDER BY u.full_name");
        Map<String, Object> response = new LinkedHashMap<>();
        response.put(
                "items",
                jdbc.query(
                        sql.toString(),
                        new BeanPropertyRowMapper<>(AdminViews.DirectoryView.class),
                        args.toArray()));
        response.put(
                "departments",
                jdbc.queryForList(
                        "SELECT DISTINCT COALESCE(p.department, '') AS department FROM admin_users"
                            + " u LEFT JOIN admin_profiles p ON p.admin_user_id = u.id WHERE"
                            + " COALESCE(p.department, '') <> '' ORDER BY 1",
                        String.class));
        return response;
    }

    @Transactional(readOnly = true)
    public AdminViews.DirectoryView getDirectoryEntry(Long id) {
        List<AdminViews.DirectoryView> rows =
                jdbc.query(
                        DIRECTORY_SELECT + "WHERE u.id = ?",
                        new BeanPropertyRowMapper<>(AdminViews.DirectoryView.class),
                        id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Directory profile not found.");
        }
        AdminViews.DirectoryView view = rows.get(0);
        view.setItems(
                jdbc.query(
                        "SELECT id, item_code, item_name, status, DATE_FORMAT(found_date,"
                            + " '%Y-%m-%d') AS found_date FROM found_items WHERE"
                            + " responsible_admin_id = ? AND status IN ('AVAILABLE','RECEIVED')"
                            + " ORDER BY id DESC",
                        new BeanPropertyRowMapper<>(AdminViews.StorageItemView.class), id));
        return view;
    }

    @Transactional
    public AdminViews.DirectoryView createDirectoryEntry(
            Long adminId, Requests.DirectoryRequest request) {
        String email = firstNonBlank(request.email(), request.officialEmail(), request.email());
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw ApiException.badRequest(
                    "A valid email address is required for the directory profile.");
        }
        if (adminUsers.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict(
                    "An administrator or faculty profile already uses that email address.");
        }
        if (!request.phoneNumber().matches("^[0-9+\\-() ]{6,40}$")) {
            throw ApiException.badRequest("Enter a valid official phone number.");
        }
        boolean portalAccess = Boolean.TRUE.equals(request.portalAccess());
        String passwordHash;
        if (portalAccess) {
            Rules.password(request.password());
            passwordHash = passwordEncoder.encode(request.password());
        } else {
            // Contact-only profile: the stored value is not a usable BCrypt hash, so login is
            // impossible.
            passwordHash = "!" + UUID.randomUUID();
        }

        AdminUser user = new AdminUser();
        user.setFullName(request.fullName().trim());
        user.setEmail(email.toLowerCase());
        user.setPasswordHash(passwordHash);
        user.setRole(portalAccess ? AdminRole.ADMIN : AdminRole.FACULTY);
        user.setActive(Boolean.TRUE);
        adminUsers.saveAndFlush(user);

        AdminProfile profile = new AdminProfile();
        profile.setAdminUserId(user.getId());
        profile.setDepartment(PublicService.nvl(request.department()).trim());
        profile.setDesignation(PublicService.nvl(request.designation()).trim());
        profile.setPhoneNumber(request.phoneNumber().trim());
        profile.setOfficialEmail(PublicService.nvl(request.officialEmail()).trim());
        profile.setBuilding(PublicService.nvl(request.building()).trim());
        profile.setFloor(PublicService.nvl(request.floor()).trim());
        profile.setCabinNumber(PublicService.nvl(request.cabinNumber()).trim());
        profile.setOfficeHours(PublicService.nvl(request.officeHours()).trim());
        profile.setPublicContactEnabled(
                request.publicContactEnabled() == null || request.publicContactEnabled());
        rules.validateProfile(profile);
        if (!profile.getPublicContactEnabled()) rules.requireUnassigned(user.getId());
        adminProfiles.saveAndFlush(profile);

        activityLogs.log(
                adminId,
                "DIRECTORY_ADDED",
                "ADMIN_USER",
                user.getId(),
                "Directory profile "
                        + PublicService.adminCode(user.getId())
                        + " ("
                        + user.getFullName()
                        + ") created.");
        return getDirectoryEntry(user.getId());
    }

    @Transactional
    public AdminViews.DirectoryView updateDirectoryEntry(
            Long adminId, Long id, Requests.DirectoryRequest request) {
        AdminUser user =
                adminUsers
                        .lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Directory profile not found."));
        String email = firstNonBlank(request.email(), request.officialEmail(), user.getEmail());
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw ApiException.badRequest(
                    "A valid email address is required for the directory profile.");
        }
        final String finalEmail = email.toLowerCase();
        adminUsers
                .findByEmailIgnoreCase(finalEmail)
                .ifPresent(
                        other -> {
                            if (!other.getId().equals(id)) {
                                throw ApiException.conflict(
                                        "Another profile already uses that email address.");
                            }
                        });
        if (!request.phoneNumber().matches("^[0-9+\\-() ]{6,40}$")) {
            throw ApiException.badRequest("Enter a valid official phone number.");
        }
        user.setFullName(request.fullName().trim());
        user.setEmail(finalEmail);
        adminUsers.saveAndFlush(user);

        AdminProfile profile =
                adminProfiles
                        .findByAdminUserId(id)
                        .orElseGet(
                                () -> {
                                    AdminProfile created = new AdminProfile();
                                    created.setAdminUserId(id);
                                    return created;
                                });
        profile.setDepartment(PublicService.nvl(request.department()).trim());
        profile.setDesignation(PublicService.nvl(request.designation()).trim());
        profile.setPhoneNumber(request.phoneNumber().trim());
        profile.setOfficialEmail(PublicService.nvl(request.officialEmail()).trim());
        profile.setBuilding(PublicService.nvl(request.building()).trim());
        profile.setFloor(PublicService.nvl(request.floor()).trim());
        profile.setCabinNumber(PublicService.nvl(request.cabinNumber()).trim());
        profile.setOfficeHours(PublicService.nvl(request.officeHours()).trim());
        profile.setPublicContactEnabled(
                request.publicContactEnabled() == null || request.publicContactEnabled());
        rules.validateProfile(profile);
        if (!profile.getPublicContactEnabled()) rules.requireUnassigned(user.getId());
        adminProfiles.saveAndFlush(profile);

        activityLogs.log(
                adminId,
                "DIRECTORY_UPDATED",
                "ADMIN_USER",
                id,
                "Contact details updated for "
                        + PublicService.adminCode(id)
                        + " ("
                        + user.getFullName()
                        + ").");
        return getDirectoryEntry(id);
    }

    @Transactional
    public AdminViews.DirectoryView setDirectoryStatus(Long adminId, Long id, boolean active) {
        AdminUser user =
                adminUsers
                        .lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Directory profile not found."));
        if (!active && id.equals(adminId)) {
            throw ApiException.badRequest("You cannot deactivate your own account.");
        }
        if (!active
                && (user.getRole() == AdminRole.ADMIN || user.getRole() == AdminRole.SUPER_ADMIN)) {
            long remaining =
                    adminUsers.countByRoleInAndActiveTrue(
                            List.of(AdminRole.ADMIN, AdminRole.SUPER_ADMIN));
            if (remaining <= 1) {
                throw ApiException.conflict(
                        "At least one active portal administrator must remain.");
            }
        }
        if (!active) rules.requireUnassigned(id);
        user.setActive(active);
        adminUsers.saveAndFlush(user);
        if (!active) {
            adminSessions.deleteByAdminUserId(id);
        }
        activityLogs.log(
                adminId,
                active ? "DIRECTORY_ACTIVATED" : "DIRECTORY_DEACTIVATED",
                "ADMIN_USER",
                id,
                PublicService.adminCode(id)
                        + " ("
                        + user.getFullName()
                        + ") "
                        + (active ? "activated" : "deactivated")
                        + ". Historical item associations were preserved.");
        return getDirectoryEntry(id);
    }

    @Transactional
    public Map<String, Object> reassignItems(Long adminId, Long fromId, Long toAdminId) {
        if (fromId.equals(toAdminId)) {
            throw ApiException.badRequest("Select a different administrator for the reassignment.");
        }
        AdminUser from =
                adminUsers
                        .lockById(fromId)
                        .orElseThrow(() -> ApiException.notFound("Directory profile not found."));
        AdminUser to = rules.custodian(toAdminId);
        List<Long> itemIds =
                jdbc.queryForList(
                        "SELECT id FROM found_items WHERE responsible_admin_id=? AND status IN"
                            + " ('RECEIVED','AVAILABLE') ORDER BY id FOR UPDATE",
                        Long.class,
                        fromId);
        String change =
                "Responsible administrator changed from "
                        + from.getFullName()
                        + " (#"
                        + fromId
                        + ") to "
                        + to.getFullName()
                        + " (#"
                        + toAdminId
                        + ").";
        for (Long itemId : itemIds) {
            jdbc.update(
                    "UPDATE found_items SET responsible_admin_id=?, updated_at=? WHERE id=?",
                    toAdminId,
                    LocalDateTime.now(),
                    itemId);
            jdbc.update(
                    "INSERT INTO custody_logs (item_id, action_type, performed_by_admin_id,"
                        + " description, event_timestamp) VALUES (?, 'RESPONSIBILITY_REASSIGNED',"
                        + " ?, ?, ?)",
                    itemId,
                    adminId,
                    change,
                    LocalDateTime.now());
            activityLogs.log(adminId, "RESPONSIBILITY_REASSIGNED", "FOUND_ITEM", itemId, change);
        }
        List<Long> pendingIds =
                jdbc.queryForList(
                        "SELECT id FROM found_item_submissions WHERE selected_admin_id=? AND"
                            + " submission_status='SUBMITTED' FOR UPDATE",
                        Long.class,
                        fromId);
        int pending = pendingIds.size();
        for (Long submissionId : pendingIds) {
            jdbc.update(
                    "UPDATE found_item_submissions SET selected_admin_id=?, updated_at=? WHERE"
                        + " id=?",
                    toAdminId,
                    LocalDateTime.now(),
                    submissionId);
            activityLogs.log(
                    adminId,
                    "SUBMISSION_REASSIGNED",
                    "FOUND_ITEM_SUBMISSION",
                    submissionId,
                    change);
        }
        activityLogs.log(
                adminId,
                "RESPONSIBILITY_REASSIGNED",
                "ADMIN_USER",
                fromId,
                itemIds.size()
                        + " item(s) and "
                        + pending
                        + " pending submission(s) reassigned to "
                        + to.getFullName()
                        + ".");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("itemsReassigned", itemIds.size());
        result.put("submissionsReassigned", pending);
        result.put("toAdminId", toAdminId);
        return result;
    }

    /* --------------------------------------------------------- categories */
    @Transactional(readOnly = true)
    public List<AdminViews.CategoryAdminView> listCategories() {
        return jdbc.query(
                "SELECT c.id, c.category_name, c.description, c.active, c.created_at, (SELECT"
                    + " COUNT(*) FROM found_items i WHERE i.category_id = c.id) AS item_count,"
                    + " (SELECT COUNT(*) FROM found_items i WHERE i.category_id = c.id AND i.status"
                    + " = 'AVAILABLE') AS available_count, (SELECT COUNT(*) FROM"
                    + " found_item_submissions s WHERE s.category_id = c.id) AS submission_count"
                    + " FROM item_categories c ORDER BY c.category_name",
                new BeanPropertyRowMapper<>(AdminViews.CategoryAdminView.class));
    }

    @Transactional
    public Map<String, Object> createCategory(Long adminId, Requests.CategoryRequest request) {
        String name = request.categoryName().trim();
        if (categories.existsByCategoryNameIgnoreCase(name)) {
            throw ApiException.conflict("A category with that name already exists.");
        }
        ItemCategory category = new ItemCategory();
        category.setCategoryName(name);
        category.setDescription(PublicService.nvl(request.description()).trim());
        category.setActive(Boolean.TRUE);
        categories.saveAndFlush(category);
        activityLogs.log(
                adminId,
                "CATEGORY_CREATED",
                "ITEM_CATEGORY",
                category.getId(),
                "Category \"" + name + "\" created.");
        return Map.of("id", category.getId());
    }

    @Transactional
    public Map<String, Object> updateCategory(
            Long adminId, Long id, Requests.CategoryRequest request) {
        ItemCategory category =
                categories
                        .lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Category not found."));
        String name = request.categoryName().trim();
        categories
                .findByCategoryNameIgnoreCase(name)
                .ifPresent(
                        other -> {
                            if (!other.getId().equals(id)) {
                                throw ApiException.conflict(
                                        "Another category already uses that name.");
                            }
                        });
        String previous = category.getCategoryName();
        category.setCategoryName(name);
        category.setDescription(PublicService.nvl(request.description()).trim());
        boolean active = request.active() == null || request.active();
        category.setActive(active);
        categories.saveAndFlush(category);
        activityLogs.log(
                adminId,
                active ? "CATEGORY_UPDATED" : "CATEGORY_DEACTIVATED",
                "ITEM_CATEGORY",
                id,
                "Category \""
                        + previous
                        + "\" updated ("
                        + (active ? "active" : "inactive")
                        + ").");
        return Map.of("id", id);
    }

    /* ----------------------------------------------------------- settings */
    @Transactional(readOnly = true)
    public Map<String, Object> getSettings() {
        Map<String, Object> settings = new LinkedHashMap<>();
        jdbc.query(
                "SELECT setting_key, setting_value FROM app_settings",
                rs -> {
                    settings.put(rs.getString("setting_key"), rs.getString("setting_value"));
                });
        coerceNumericSettings(settings);
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("admins", jdbc.queryForObject("SELECT COUNT(*) FROM admin_users", Long.class));
        counts.put(
                "portalAdmins",
                adminUsers.countByRoleInAndActiveTrue(
                        List.of(AdminRole.ADMIN, AdminRole.SUPER_ADMIN)));
        counts.put("items", jdbc.queryForObject("SELECT COUNT(*) FROM found_items", Long.class));
        counts.put(
                "submissions",
                jdbc.queryForObject("SELECT COUNT(*) FROM found_item_submissions", Long.class));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("settings", settings);
        response.put("counts", counts);
        return response;
    }

    @Transactional
    public Map<String, Object> updateSettings(Long adminId, Requests.SettingsRequest request) {
        int maxSize = request.maxImageSizeMb() == null ? 5 : request.maxImageSizeMb();
        int maxFiles =
                request.maxImagesPerSubmission() == null ? 5 : request.maxImagesPerSubmission();
        if (maxSize < 1 || maxSize > 10) {
            throw ApiException.badRequest("Maximum photograph size must be between 1 and 10 MB.");
        }
        if (maxFiles < 1 || maxFiles > 5) {
            throw ApiException.badRequest("Photographs per submission must be between 1 and 5.");
        }
        writeSetting("siteName", request.siteName().trim());
        writeSetting("collegeName", request.collegeName().trim());
        writeSetting("supportEmail", PublicService.nvl(request.supportEmail()).trim());
        writeSetting("defaultOfficeHours", PublicService.nvl(request.defaultOfficeHours()).trim());
        writeSetting("publicNotice", PublicService.nvl(request.publicNotice()).trim());
        writeSetting("maxImageSizeMb", String.valueOf(maxSize));
        writeSetting("maxImagesPerSubmission", String.valueOf(maxFiles));
        activityLogs.log(
                adminId,
                "SETTINGS_UPDATED",
                "APP_SETTINGS",
                "app_settings",
                "Application settings updated.");
        return getSettings();
    }

    private void writeSetting(String key, String value) {
        jdbc.update(
                "INSERT INTO app_settings (setting_key, setting_value) VALUES (?, ?) "
                        + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)",
                key,
                value);
    }

    /** Upload limits are stored as text; expose them as numbers in the API. */
    private void coerceNumericSettings(Map<String, Object> settings) {
        for (String key : List.of("maxImageSizeMb", "maxImagesPerSubmission")) {
            Object value = settings.get(key);
            if (value == null) {
                continue;
            }
            try {
                settings.put(key, Integer.parseInt(String.valueOf(value).trim()));
            } catch (NumberFormatException ignored) {
                // keep the stored value when it is not numeric
            }
        }
    }

    private String firstNonBlank(String preferred, String fallback, String last) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return last;
    }
}
