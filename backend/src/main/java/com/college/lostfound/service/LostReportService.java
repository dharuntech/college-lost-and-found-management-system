package com.college.lostfound.service;

import com.college.lostfound.dto.PublicViews;
import com.college.lostfound.entity.LostItemReport;
import com.college.lostfound.entity.LostReportMatch;
import com.college.lostfound.entity.StudentNotification;
import com.college.lostfound.enums.LostReportStatus;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.LostItemReportRepository;
import com.college.lostfound.repository.StudentNotificationRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class LostReportService {

    private final LostItemReportRepository reports;
    private final StudentNotificationRepository notifications;
    private final ItemCodeService itemCodes;
    private final FileStorageService fileStorage;
    private final ActivityLogService activityLogs;
    private final Rules rules;
    private final JdbcTemplate jdbc;

    public record LostReportInput(
            String itemName,
            Long categoryId,
            String brand,
            String colour,
            String description,
            String privateIdentifyingDetails,
            String lostLocation,
            LocalDate lostDate,
            String lostTime) {}

    @Transactional(readOnly = true)
    public Map<String, Object> listActiveReports(
            Long viewerStudentId,
            int page,
            int pageSize,
            String search,
            Long categoryId,
            String location) {
        StringBuilder where =
                new StringBuilder(" WHERE r.status IN ('OPEN', 'MATCH_REPORTED')");
        List<Object> args = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim() + "%";
            where.append(
                    " AND (r.report_reference LIKE ? OR r.item_name LIKE ? OR r.description LIKE ?"
                        + " OR r.brand LIKE ? OR r.colour LIKE ?)");
            args.addAll(List.of(like, like, like, like, like));
        }
        if (categoryId != null) {
            where.append(" AND r.category_id = ?");
            args.add(categoryId);
        }
        if (location != null && !location.isBlank()) {
            where.append(" AND r.lost_location LIKE ?");
            args.add("%" + location.trim() + "%");
        }
        Long total =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM lost_item_reports r" + where,
                        Long.class,
                        args.toArray());
        long totalCount = total == null ? 0 : total;
        int totalPages = (int) Math.max(1, (totalCount + pageSize - 1) / pageSize);
        int safePage = Math.min(Math.max(page, 1), totalPages);

        List<Object> paged = new ArrayList<>(args);
        paged.add(pageSize);
        paged.add((safePage - 1) * pageSize);

        String sql =
                "SELECT r.id, r.report_reference, r.student_user_id, r.item_name, r.category_id,"
                    + " c.category_name, r.brand, r.colour, r.description, r.lost_location,"
                    + " DATE_FORMAT(r.lost_date, '%Y-%m-%d') AS lost_date, r.lost_time,"
                    + " r.photo_path, r.status, r.created_at FROM lost_item_reports r JOIN"
                    + " item_categories c ON c.id = r.category_id"
                        + where
                        + " ORDER BY CASE WHEN r.status = 'OPEN' THEN 0 ELSE 1 END, r.created_at"
                        + " DESC LIMIT ? OFFSET ?";

        List<Map<String, Object>> rows =
                jdbc.query(
                        sql,
                        (rs, rowNum) -> {
                            long ownerId = rs.getLong("student_user_id");
                            boolean isOwner = ownerId == viewerStudentId;
                            String status = rs.getString("status");
                            String photoPath = rs.getString("photo_path");
                            Map<String, Object> m = new LinkedHashMap<>();
                            m.put("id", rs.getLong("id"));
                            m.put("reportReference", rs.getString("report_reference"));
                            m.put("itemName", rs.getString("item_name"));
                            m.put("categoryId", rs.getLong("category_id"));
                            m.put("categoryName", rs.getString("category_name"));
                            m.put("brand", rs.getString("brand"));
                            m.put("colour", rs.getString("colour"));
                            m.put("description", rs.getString("description"));
                            m.put("lostLocation", rs.getString("lost_location"));
                            m.put("lostDate", rs.getString("lost_date"));
                            m.put("lostTime", rs.getString("lost_time"));
                            m.put(
                                    "photoUrl",
                                    photoPath != null && !photoPath.isBlank()
                                            ? "/api/media/lost-report/" + photoPath
                                            : "");
                            m.put("status", status);
                            m.put("owner", isOwner);
                            m.put("canReportMatch", "OPEN".equals(status) && !isOwner);
                            m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
                            return m;
                        },
                        paged.toArray());

        return Map.of(
                "items", rows,
                "page", safePage,
                "pageSize", pageSize,
                "total", totalCount,
                "totalPages", totalPages);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMyReports(Long studentId) {
        String sql =
                "SELECT r.id, r.report_reference, r.item_name, r.category_id, c.category_name,"
                    + " r.brand, r.colour, r.description, r.private_identifying_details,"
                    + " r.lost_location, DATE_FORMAT(r.lost_date, '%Y-%m-%d') AS lost_date,"
                    + " r.lost_time, r.photo_path, r.status, r.created_at, r.updated_at,"
                    + " COALESCE(fi.item_code, '') AS item_code,"
                    + " COALESCE(u.id, 0) AS admin_id, COALESCE(u.full_name, '') AS admin_name,"
                    + " COALESCE(p.department, '') AS admin_department,"
                    + " COALESCE(p.designation, '') AS admin_designation,"
                    + " COALESCE(p.phone_number, '') AS admin_phone,"
                    + " COALESCE(p.official_email, '') AS admin_email,"
                    + " COALESCE(p.building, '') AS admin_building,"
                    + " COALESCE(p.floor, '') AS admin_floor,"
                    + " COALESCE(p.cabin_number, '') AS admin_cabin,"
                    + " COALESCE(p.office_hours, '') AS admin_hours "
                    + "FROM lost_item_reports r "
                    + "JOIN item_categories c ON c.id = r.category_id "
                    + "LEFT JOIN found_items fi ON fi.id = r.matched_item_id "
                    + "LEFT JOIN found_item_submissions fs ON fs.id = r.matched_submission_id "
                    + "LEFT JOIN admin_users u ON u.id = COALESCE(fi.responsible_admin_id, fs.selected_admin_id) "
                    + "LEFT JOIN admin_profiles p ON p.admin_user_id = u.id "
                    + "WHERE r.student_user_id = ? ORDER BY r.created_at DESC";
        return jdbc.query(
                sql,
                (rs, rowNum) -> {
                    String photoPath = rs.getString("photo_path");
                    String status = rs.getString("status");
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("reportReference", rs.getString("report_reference"));
                    m.put("itemName", rs.getString("item_name"));
                    m.put("categoryId", rs.getLong("category_id"));
                    m.put("categoryName", rs.getString("category_name"));
                    m.put("brand", rs.getString("brand"));
                    m.put("colour", rs.getString("colour"));
                    m.put("description", rs.getString("description"));
                    m.put("privateIdentifyingDetails", rs.getString("private_identifying_details"));
                    m.put("lostLocation", rs.getString("lost_location"));
                    m.put("lostDate", rs.getString("lost_date"));
                    m.put("lostTime", rs.getString("lost_time"));
                    m.put(
                            "photoUrl",
                            photoPath != null && !photoPath.isBlank()
                                    ? "/api/media/lost-report/" + photoPath
                                    : "");
                    m.put("status", status);
                    m.put("itemCode", rs.getString("item_code"));
                    m.put("canEdit", "OPEN".equals(status));
                    m.put("canClose", "OPEN".equals(status));
                    m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
                    m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
                    long adminId = rs.getLong("admin_id");
                    if (adminId > 0) {
                        PublicViews.AdminContact admin = new PublicViews.AdminContact();
                        admin.setAdminId(adminId);
                        admin.setFullName(rs.getString("admin_name"));
                        admin.setDepartment(rs.getString("admin_department"));
                        admin.setDesignation(rs.getString("admin_designation"));
                        admin.setPhoneNumber(rs.getString("admin_phone"));
                        admin.setEmail(rs.getString("admin_email"));
                        admin.setBuilding(rs.getString("admin_building"));
                        admin.setFloor(rs.getString("admin_floor"));
                        admin.setCabinNumber(rs.getString("admin_cabin"));
                        admin.setOfficeHours(rs.getString("admin_hours"));
                        m.put("adminContact", admin);
                    }
                    return m;
                },
                studentId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getReport(Long id, Long viewerStudentId) {
        LostItemReport r =
                reports.findById(id)
                        .orElseThrow(() -> ApiException.notFound("Lost item report not found."));
        boolean isOwner = r.getStudentUserId().equals(viewerStudentId);
        if ((r.getStatus() == LostReportStatus.CLOSED || r.getStatus() == LostReportStatus.RETURNED)
                && !isOwner) {
            throw ApiException.notFound("This lost item report is no longer active.");
        }
        String categoryName =
                jdbc.queryForObject(
                        "SELECT category_name FROM item_categories WHERE id = ?",
                        String.class,
                        r.getCategoryId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("reportReference", r.getReportReference());
        m.put("itemName", r.getItemName());
        m.put("categoryId", r.getCategoryId());
        m.put("categoryName", categoryName);
        m.put("brand", r.getBrand());
        m.put("colour", r.getColour());
        m.put("description", r.getDescription());
        m.put("lostLocation", r.getLostLocation());
        m.put("lostDate", r.getLostDate().toString());
        m.put("lostTime", r.getLostTime());
        m.put(
                "photoUrl",
                r.getPhotoPath() != null && !r.getPhotoPath().isBlank()
                        ? "/api/media/lost-report/" + r.getPhotoPath()
                        : "");
        m.put("status", r.getStatus().name());
        m.put("owner", isOwner);
        m.put("canReportMatch", r.getStatus() == LostReportStatus.OPEN && !isOwner);
        m.put("canEdit", isOwner && r.getStatus() == LostReportStatus.OPEN);
        m.put("canClose", isOwner && r.getStatus() == LostReportStatus.OPEN);
        m.put("createdAt", r.getCreatedAt());
        if (isOwner) {
            m.put("privateIdentifyingDetails", r.getPrivateIdentifyingDetails());
            if (r.getMatchedItemId() != null) {
                String code =
                        jdbc.queryForObject(
                                "SELECT item_code FROM found_items WHERE id = ?",
                                String.class,
                                r.getMatchedItemId());
                m.put("itemCode", code == null ? "" : code);
            }
            if (r.getMatchedItemId() != null || r.getMatchedSubmissionId() != null) {
                List<PublicViews.AdminContact> admins =
                        jdbc.query(
                                "SELECT u.id AS admin_id, u.full_name,"
                                    + " COALESCE(p.department,'') AS department,"
                                    + " COALESCE(p.designation,'') AS designation,"
                                    + " COALESCE(p.phone_number,'') AS phone_number,"
                                    + " COALESCE(p.official_email,'') AS email,"
                                    + " COALESCE(p.building,'') AS building,"
                                    + " COALESCE(p.floor,'') AS floor,"
                                    + " COALESCE(p.cabin_number,'') AS cabin_number,"
                                    + " COALESCE(p.office_hours,'') AS office_hours FROM"
                                    + " lost_item_reports lr LEFT JOIN found_items fi ON fi.id ="
                                    + " lr.matched_item_id LEFT JOIN found_item_submissions fs ON"
                                    + " fs.id = lr.matched_submission_id JOIN admin_users u ON u.id"
                                    + " = COALESCE(fi.responsible_admin_id, fs.selected_admin_id)"
                                    + " LEFT JOIN admin_profiles p ON p.admin_user_id = u.id WHERE"
                                    + " lr.id = ?",
                                (rs, rn) -> {
                                    PublicViews.AdminContact c = new PublicViews.AdminContact();
                                    c.setAdminId(rs.getLong("admin_id"));
                                    c.setFullName(rs.getString("full_name"));
                                    c.setDepartment(rs.getString("department"));
                                    c.setDesignation(rs.getString("designation"));
                                    c.setPhoneNumber(rs.getString("phone_number"));
                                    c.setEmail(rs.getString("email"));
                                    c.setBuilding(rs.getString("building"));
                                    c.setFloor(rs.getString("floor"));
                                    c.setCabinNumber(rs.getString("cabin_number"));
                                    c.setOfficeHours(rs.getString("office_hours"));
                                    return c;
                                },
                                r.getId());
                if (!admins.isEmpty()) m.put("adminContact", admins.get(0));
            }
        }
        return m;
    }

    @Transactional
    public Map<String, Object> createReport(
            Long studentId, LostReportInput input, MultipartFile photo) {
        rules.activeCategory(input.categoryId());
        if (input.description() == null || input.description().trim().length() < 10) {
            throw ApiException.badRequest("Describe the lost item in at least 10 characters.");
        }
        String photoPath = fileStorage.storeLostReportPhoto(photo);
        String ref = itemCodes.nextLostReportReference();

        LostItemReport report = new LostItemReport();
        report.setReportReference(ref);
        report.setStudentUserId(studentId);
        report.setItemName(input.itemName().trim());
        report.setCategoryId(input.categoryId());
        report.setBrand(PublicService.nvl(input.brand()).trim());
        report.setColour(PublicService.nvl(input.colour()).trim());
        report.setDescription(input.description().trim());
        report.setPrivateIdentifyingDetails(
                PublicService.nvl(input.privateIdentifyingDetails()).trim());
        report.setLostLocation(input.lostLocation().trim());
        report.setLostDate(input.lostDate());
        report.setLostTime(PublicService.nvl(input.lostTime()).trim());
        report.setPhotoPath(photoPath);
        report.setStatus(LostReportStatus.OPEN);
        LostItemReport saved = reports.saveAndFlush(report);

        activityLogs.log(
                null,
                "LOST_REPORT_CREATED",
                "LOST_ITEM_REPORT",
                saved.getId(),
                ref + " (" + saved.getItemName() + ") reported by student #" + studentId + ".");
        return Map.of(
                "id", saved.getId(),
                "reportReference", ref,
                "message", "Your lost item report has been recorded.");
    }

    @Transactional
    public Map<String, Object> updateReport(Long studentId, Long id, LostReportInput input) {
        LostItemReport report =
                reports.lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Lost item report not found."));
        if (!report.getStudentUserId().equals(studentId)) {
            throw ApiException.forbidden("You can only edit your own lost item reports.");
        }
        if (report.getStatus() != LostReportStatus.OPEN) {
            throw ApiException.conflict(
                    "Only open lost item reports can be edited.");
        }
        rules.activeCategory(input.categoryId());
        if (input.description() == null || input.description().trim().length() < 10) {
            throw ApiException.badRequest("Describe the lost item in at least 10 characters.");
        }
        report.setItemName(input.itemName().trim());
        report.setCategoryId(input.categoryId());
        report.setBrand(PublicService.nvl(input.brand()).trim());
        report.setColour(PublicService.nvl(input.colour()).trim());
        report.setDescription(input.description().trim());
        report.setPrivateIdentifyingDetails(
                PublicService.nvl(input.privateIdentifyingDetails()).trim());
        report.setLostLocation(input.lostLocation().trim());
        report.setLostDate(input.lostDate());
        report.setLostTime(PublicService.nvl(input.lostTime()).trim());
        reports.saveAndFlush(report);

        activityLogs.log(
                null,
                "LOST_REPORT_UPDATED",
                "LOST_ITEM_REPORT",
                report.getId(),
                report.getReportReference() + " updated by owner.");
        return getReport(id, studentId);
    }

    @Transactional
    public Map<String, Object> closeReport(Long studentId, Long id) {
        LostItemReport report =
                reports.lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Lost item report not found."));
        if (!report.getStudentUserId().equals(studentId)) {
            throw ApiException.forbidden("You can only close your own lost item reports.");
        }
        if (report.getStatus() != LostReportStatus.OPEN) {
            throw ApiException.conflict(
                    "Only open lost item reports can be closed.");
        }
        report.setStatus(LostReportStatus.CLOSED);
        reports.saveAndFlush(report);
        activityLogs.log(
                null,
                "LOST_REPORT_CLOSED",
                "LOST_ITEM_REPORT",
                report.getId(),
                report.getReportReference() + " closed by owner.");
        return Map.of("ok", true, "status", report.getStatus().name());
    }

    @Transactional
    public void notify(
            Long studentUserId,
            LostItemReport report,
            LostReportMatch match,
            String type,
            String title,
            String message,
            String adminName,
            String itemCode,
            String matchStatus) {
        StudentNotification n = new StudentNotification();
        n.setStudentUserId(studentUserId);
        n.setLostReportId(report != null ? report.getId() : null);
        n.setMatchId(match != null ? match.getId() : null);
        n.setNotificationType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setReportReference(report != null ? report.getReportReference() : "");
        n.setItemName(report != null ? report.getItemName() : "");
        n.setAdminName(adminName == null ? "" : adminName);
        n.setItemCode(itemCode == null ? "" : itemCode);
        n.setMatchStatus(matchStatus == null ? "" : matchStatus);
        n.setIsRead(Boolean.FALSE);
        StudentNotification saved = notifications.saveAndFlush(n);
        activityLogs.log(
                null,
                "STUDENT_NOTIFICATION_CREATED",
                "STUDENT_NOTIFICATION",
                saved.getId(),
                type + " notification created for " + n.getReportReference() + ".");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listNotifications(Long studentId) {
        long unread = notifications.countByStudentUserIdAndIsReadFalse(studentId);
        List<Map<String, Object>> list =
                notifications.findByStudentUserIdOrderByCreatedAtDesc(studentId).stream()
                        .map(
                                n -> {
                                    Map<String, Object> m = new LinkedHashMap<>();
                                    m.put("id", n.getId());
                                    m.put("lostReportId", n.getLostReportId());
                                    m.put("notificationType", n.getNotificationType());
                                    m.put("title", n.getTitle());
                                    m.put("message", n.getMessage());
                                    m.put("reportReference", n.getReportReference());
                                    m.put("itemName", n.getItemName());
                                    m.put("adminName", n.getAdminName());
                                    m.put("itemCode", n.getItemCode());
                                    m.put("matchStatus", n.getMatchStatus());
                                    m.put("isRead", Boolean.TRUE.equals(n.getIsRead()));
                                    m.put("readAt", n.getReadAt());
                                    m.put("createdAt", n.getCreatedAt());
                                    return m;
                                })
                        .toList();
        return Map.of("unreadCount", unread, "notifications", list);
    }

    @Transactional
    public Map<String, Object> markNotificationRead(Long studentId, Long notificationId) {
        StudentNotification n =
                notifications
                        .findByIdAndStudentUserId(notificationId, studentId)
                        .orElseThrow(() -> ApiException.notFound("Notification not found."));
        if (!Boolean.TRUE.equals(n.getIsRead())) {
            n.setIsRead(Boolean.TRUE);
            n.setReadAt(LocalDateTime.now());
            notifications.saveAndFlush(n);
            activityLogs.log(
                    null,
                    "STUDENT_NOTIFICATION_READ",
                    "STUDENT_NOTIFICATION",
                    n.getId(),
                    "Notification marked read for " + n.getReportReference() + ".");
        }
        return Map.of("ok", true);
    }

    @Transactional
    public Map<String, Object> markAllNotificationsRead(Long studentId) {
        jdbc.update(
                "UPDATE student_notifications SET is_read = 1, read_at = ? WHERE student_user_id ="
                    + " ? AND is_read = 0",
                LocalDateTime.now(),
                studentId);
        return Map.of("ok", true);
    }
}
