package com.college.lostfound.service;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.PublicViews;
import com.college.lostfound.dto.SubmissionCreateRequest;
import com.college.lostfound.entity.FoundItemSubmission;
import com.college.lostfound.entity.LostItemReport;
import com.college.lostfound.entity.LostReportMatch;
import com.college.lostfound.enums.LostReportStatus;
import com.college.lostfound.enums.MatchStatus;
import com.college.lostfound.enums.SubmissionStatus;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.FoundItemSubmissionRepository;
import com.college.lostfound.repository.LostItemReportRepository;
import com.college.lostfound.repository.LostReportMatchRepository;

import lombok.Data;
import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Read-side and submission services for the public (unauthenticated) website. */
@Service
@RequiredArgsConstructor
public class PublicService {

    private final JdbcTemplate jdbc;
    private final FileStorageService fileStorage;
    private final ItemCodeService itemCodes;
    private final FoundItemSubmissionRepository submissions;
    private final LostItemReportRepository lostReports;
    private final LostReportMatchRepository lostReportMatches;
    private final LostReportService lostReportService;
    private final Rules rules;
    private final ActivityLogService activity;

    private static final String ITEM_SELECT =
            "SELECT i.id AS id, i.item_code, i.item_name, i.brand, i.colour, i.public_description,"
                + " i.found_location, DATE_FORMAT(i.found_date, '%Y-%m-%d') AS found_date,"
                + " i.status, i.published_at, c.id AS category_id, c.category_name, u.id AS"
                + " admin_id, u.full_name AS admin_name, p.department AS admin_department,"
                + " p.designation AS admin_designation, p.phone_number AS admin_phone,"
                + " COALESCE(p.official_email, '') AS admin_email, p.building AS admin_building,"
                + " p.floor AS admin_floor, p.cabin_number AS admin_cabin, p.office_hours AS"
                + " admin_office_hours, (SELECT ii.file_path FROM item_images ii WHERE ii.item_id ="
                + " i.id ORDER BY ii.id LIMIT 1) AS cover_image, (SELECT COUNT(*) FROM item_images"
                + " ii WHERE ii.item_id = i.id) AS image_count FROM found_items i JOIN"
                + " item_categories c ON c.id = i.category_id JOIN admin_users u ON u.id ="
                + " i.responsible_admin_id JOIN admin_profiles p ON p.admin_user_id = u.id ";

    @Data
    public static class PublicRow {
        private Long id;
        private String itemCode;
        private String itemName;
        private String brand;
        private String colour;
        private String publicDescription;
        private String foundLocation;
        private String foundDate;
        private String status;
        private LocalDateTime publishedAt;
        private Long categoryId;
        private String categoryName;
        private Long adminId;
        private String adminName;
        private String adminDepartment;
        private String adminDesignation;
        private String adminPhone;
        private String adminEmail;
        private String adminBuilding;
        private String adminFloor;
        private String adminCabin;
        private String adminOfficeHours;
        private String coverImage;
        private Integer imageCount;
    }

    private PublicViews.ItemCard toCard(PublicRow row) {
        PublicViews.AdminContact contact = new PublicViews.AdminContact();
        contact.setAdminId(row.getAdminId());
        contact.setAdminCode(adminCode(row.getAdminId()));
        contact.setFullName(row.getAdminName());
        contact.setDepartment(nvl(row.getAdminDepartment()));
        contact.setDesignation(nvl(row.getAdminDesignation()));
        contact.setPhoneNumber(nvl(row.getAdminPhone()));
        contact.setEmail(nvl(row.getAdminEmail()));
        contact.setBuilding(nvl(row.getAdminBuilding()));
        contact.setFloor(nvl(row.getAdminFloor()));
        contact.setCabinNumber(nvl(row.getAdminCabin()));
        contact.setOfficeHours(nvl(row.getAdminOfficeHours()));

        PublicViews.ItemCard card = new PublicViews.ItemCard();
        card.setId(row.getId());
        card.setItemCode(row.getItemCode());
        card.setItemName(row.getItemName());
        card.setBrand(nvl(row.getBrand()));
        card.setColour(nvl(row.getColour()));
        card.setPublicDescription(nvl(row.getPublicDescription()));
        card.setFoundLocation(row.getFoundLocation());
        card.setFoundDate(row.getFoundDate());
        card.setStatus(row.getStatus());
        card.setPublishedAt(row.getPublishedAt());
        card.setCategoryId(row.getCategoryId());
        card.setCategoryName(row.getCategoryName());
        card.setImageCount(row.getImageCount() == null ? 0 : row.getImageCount());
        card.setCoverImageUrl(
                row.getCoverImage() == null ? null : "/api/media/" + row.getCoverImage());
        card.setResponsibleAdmin(contact);
        return card;
    }

    @Transactional(readOnly = true)
    public AdminViews.PageResult<PublicViews.ItemCard> listItems(
            int page,
            int size,
            String search,
            Long categoryId,
            String location,
            String dateFrom,
            String dateTo,
            String sort) {
        Rules.dates(dateFrom, dateTo);
        StringBuilder where =
                new StringBuilder(
                        " WHERE i.status='AVAILABLE' AND u.active=1 AND"
                            + " p.public_contact_enabled=1");
        List<Object> args = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            where.append(
                    " AND (i.item_name LIKE ? OR i.item_code LIKE ? OR i.public_description LIKE ? "
                            + "OR i.found_location LIKE ? OR i.brand LIKE ? OR i.colour LIKE ?)");
            String like = "%" + search.trim() + "%";
            for (int i = 0; i < 6; i++) {
                args.add(like);
            }
        }
        if (categoryId != null) {
            where.append(" AND i.category_id = ?");
            args.add(categoryId);
        }
        if (location != null && !location.isBlank()) {
            where.append(" AND i.found_location LIKE ?");
            args.add("%" + location.trim() + "%");
        }
        if (dateFrom != null && dateFrom.matches("\\d{4}-\\d{2}-\\d{2}")) {
            where.append(" AND i.found_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && dateTo.matches("\\d{4}-\\d{2}-\\d{2}")) {
            where.append(" AND i.found_date <= ?");
            args.add(dateTo);
        }
        String orderBy =
                "oldest".equals(sort)
                        ? " ORDER BY i.published_at ASC, i.id ASC"
                        : "name".equals(sort)
                                ? " ORDER BY i.item_name ASC"
                                : "found_desc".equals(sort)
                                        ? " ORDER BY i.found_date DESC, i.id DESC"
                                        : " ORDER BY i.published_at DESC, i.id DESC";

        Long total =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM found_items i JOIN admin_users u ON"
                            + " u.id=i.responsible_admin_id JOIN admin_profiles p ON"
                            + " p.admin_user_id=u.id"
                                + where,
                        Long.class,
                        args.toArray());
        List<Object> pagedArgs = new ArrayList<>(args);
        pagedArgs.add(size);
        pagedArgs.add((page - 1) * size);
        List<PublicRow> rows =
                jdbc.query(
                        ITEM_SELECT + where + orderBy + " LIMIT ? OFFSET ?",
                        new BeanPropertyRowMapper<>(PublicRow.class),
                        pagedArgs.toArray());

        AdminViews.PageResult<PublicViews.ItemCard> result = new AdminViews.PageResult<>();
        result.setItems(rows.stream().map(this::toCard).toList());
        result.setPage(page);
        result.setPageSize(size);
        result.setTotal(total == null ? 0 : total);
        result.setTotalPages(
                (int) Math.max(1, Math.ceil((total == null ? 0 : total) / (double) size)));
        return result;
    }

    @Transactional(readOnly = true)
    public PublicViews.ItemDetail getItem(String itemCode) {
        String code = itemCode == null ? "" : itemCode.trim().toUpperCase();
        List<PublicRow> rows =
                jdbc.query(
                        ITEM_SELECT
                                + " WHERE i.item_code = ? AND i.status='AVAILABLE' AND u.active=1"
                                + " AND p.public_contact_enabled=1",
                        new BeanPropertyRowMapper<>(PublicRow.class),
                        code);
        if (rows.isEmpty()) throw ApiException.notFound("This item is not currently available.");
        PublicRow row = rows.get(0);
        PublicViews.ItemCard card = toCard(row);
        PublicViews.ItemDetail detail = new PublicViews.ItemDetail();
        detail.setId(card.getId());
        detail.setItemCode(card.getItemCode());
        detail.setItemName(card.getItemName());
        detail.setBrand(card.getBrand());
        detail.setColour(card.getColour());
        detail.setPublicDescription(card.getPublicDescription());
        detail.setFoundLocation(card.getFoundLocation());
        detail.setFoundDate(card.getFoundDate());
        detail.setStatus(card.getStatus());
        detail.setPublishedAt(card.getPublishedAt());
        detail.setCategoryId(card.getCategoryId());
        detail.setCategoryName(card.getCategoryName());
        detail.setCoverImageUrl(card.getCoverImageUrl());
        detail.setImageCount(card.getImageCount());
        detail.setResponsibleAdmin(card.getResponsibleAdmin());
        detail.setCategoryDescription(
                nvl(
                        jdbc.queryForObject(
                                "SELECT description FROM item_categories WHERE id = ?",
                                String.class,
                                row.getCategoryId())));
        detail.setImages(
                jdbc.query(
                        "SELECT id, CONCAT('/api/media/', file_path) AS url "
                                + "FROM item_images WHERE item_id = ? ORDER BY id",
                        new BeanPropertyRowMapper<>(PublicViews.ImageView.class),
                        row.getId()));
        return detail;
    }

    @Transactional(readOnly = true)
    public List<PublicViews.Category> listCategories(boolean listing) {
        return jdbc.query(
                "SELECT c.id AS id, c.category_name AS category_name, c.description AS description,"
                    + " (SELECT COUNT(*) FROM found_items i WHERE i.category_id = c.id AND i.status"
                    + " = 'AVAILABLE') AS item_count FROM item_categories c WHERE c.active=1 OR (?"
                    + " AND EXISTS (SELECT 1 FROM found_items i WHERE i.category_id=c.id AND"
                    + " i.status='AVAILABLE')) ORDER BY c.category_name",
                new BeanPropertyRowMapper<>(PublicViews.Category.class),
                listing);
    }

    @Transactional(readOnly = true)
    public List<PublicViews.AdminListItem> listAdmins() {
        String sql =
                "SELECT u.id AS admin_id, CONCAT('ADMIN-', LPAD(u.id, 4, '0')) AS admin_code,"
                    + " u.full_name AS full_name, COALESCE(p.department, '') AS department,"
                    + " COALESCE(p.designation, '') AS designation, COALESCE(p.phone_number, '') AS"
                    + " phone_number, COALESCE(p.official_email, '') AS email, COALESCE(p.building,"
                    + " '') AS building, COALESCE(p.floor, '') AS floor, COALESCE(p.cabin_number,"
                    + " '') AS cabin_number, COALESCE(p.office_hours, '') AS office_hours, (SELECT"
                    + " COUNT(*) FROM found_items i WHERE i.responsible_admin_id = u.id AND"
                    + " i.status = 'AVAILABLE') AS item_count FROM admin_users u JOIN"
                    + " admin_profiles p ON p.admin_user_id = u.id WHERE u.active = 1 AND"
                    + " p.public_contact_enabled=1 ORDER BY u.full_name";
        return jdbc.query(sql, new BeanPropertyRowMapper<>(PublicViews.AdminListItem.class));
    }

    @Transactional(readOnly = true)
    public PublicViews.AdminListItem getAdmin(Long adminId) {
        return listAdmins().stream()
                .filter(admin -> admin.getAdminId().equals(adminId))
                .findFirst()
                .orElseThrow(
                        () ->
                                ApiException.notFound(
                                        "That administrator profile is not available."));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> branding() {
        Map<String, Object> info = new LinkedHashMap<>();
        for (Map<String, Object> setting : settingRows()) {
            String key = String.valueOf(setting.get("setting_key"));
            if (List.of(
                            "siteName",
                            "collegeName",
                            "supportEmail",
                            "defaultOfficeHours",
                            "publicNotice")
                    .contains(key)) {
                info.put(key, setting.get("setting_value"));
            }
        }
        return info;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put(
                "availableItems",
                count("SELECT COUNT(*) FROM found_items WHERE status = 'AVAILABLE'"));
        stats.put(
                "returnedItems",
                count("SELECT COUNT(*) FROM found_items WHERE status = 'RETURNED'"));
        stats.put("categories", count("SELECT COUNT(*) FROM item_categories WHERE active = 1"));
        stats.put(
                "admins",
                count(
                        "SELECT COUNT(*) FROM admin_users u JOIN admin_profiles p ON"
                            + " p.admin_user_id = u.id WHERE u.active = 1 AND"
                            + " p.public_contact_enabled=1"));
        stats.put(
                "lastPublishedAt",
                jdbc.queryForObject(
                        "SELECT MAX(published_at) FROM found_items WHERE status = 'AVAILABLE'",
                        LocalDateTime.class));
        for (Map<String, Object> setting : settingRows()) {
            String key = String.valueOf(setting.get("setting_key"));
            if (List.of(
                            "siteName",
                            "collegeName",
                            "supportEmail",
                            "defaultOfficeHours",
                            "publicNotice")
                    .contains(key)) {
                stats.put(key, setting.get("setting_value"));
            }
        }
        var limits = fileStorage.limits();
        stats.put("maxImagesPerSubmission", limits.maxImagesPerSubmission());
        stats.put("maxImageSizeMb", limits.maxImageSizeMb());
        stats.put("campusTime", LocalDateTime.now().withNano(0));
        return stats;
    }

    private List<Map<String, Object>> settingRows() {
        return jdbc.queryForList("SELECT setting_key, setting_value FROM app_settings");
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }

    /** No public listing or official item ID is created here. */
    @Transactional
    public Map<String, Object> createSubmission(
            SubmissionCreateRequest request, List<MultipartFile> images) {
        return createSubmission(request, images, null);
    }

    /** No public listing or official item ID is created here. */
    @Transactional
    public Map<String, Object> createSubmission(
            SubmissionCreateRequest request, List<MultipartFile> images, Long studentUserId) {
        rules.activeCategory(request.categoryId());
        var custodian = rules.custodian(request.selectedAdminId());
        if (request.description().trim().length() < 10)
            throw ApiException.badRequest("Describe the item in at least 10 characters.");
        LostItemReport linkedReport = null;
        if (request.lostReportId() != null) {
            linkedReport =
                    lostReports
                            .lockById(request.lostReportId())
                            .orElseThrow(
                                    () -> ApiException.notFound("Lost item report not found."));
            if (linkedReport.getStatus() != LostReportStatus.OPEN) {
                throw ApiException.conflict(
                        "This lost item report already has an active match or is closed.");
            }
            if (studentUserId != null && studentUserId.equals(linkedReport.getStudentUserId())) {
                throw ApiException.badRequest(
                        "You cannot report a match on your own lost item report.");
            }
        }
        // Fingerprint an exact retry without including a photograph filename or persisting raw
        // contact data in logs.
        String fingerprint =
                AuthService.sha256(
                        String.join(
                                        "|",
                                        request.itemName().trim(),
                                        request.categoryId().toString(),
                                        request.foundDate().toString(),
                                        request.foundTime(),
                                        request.foundLocation().trim(),
                                        request.finderPhone().replaceAll("[^0-9]", ""),
                                        request.selectedAdminId().toString(),
                                        request.description().trim(),
                                        request.identifyingDetails().trim())
                                .toLowerCase(Locale.ROOT));
        if (submissions.existsBySubmissionFingerprint(fingerprint)) {
            throw ApiException.conflict(
                    "This submission has already been recorded. Contact the administrator for"
                        + " follow-up.");
        }
        String reference = itemCodes.nextSubmissionReference();
        FoundItemSubmission submission = new FoundItemSubmission();
        submission.setSubmissionReference(reference);
        submission.setSubmissionFingerprint(fingerprint);
        submission.setFinderName(request.finderName().trim());
        submission.setFinderRegisterNumber(nvl(request.finderRegisterNumber()).trim());
        submission.setFinderDepartment(request.finderDepartment().trim());
        submission.setFinderPhone(request.finderPhone().trim());
        submission.setItemName(request.itemName().trim());
        submission.setCategoryId(request.categoryId());
        submission.setBrand(nvl(request.brand()).trim());
        submission.setColour(nvl(request.colour()).trim());
        submission.setDescription(request.description().trim());
        submission.setIdentifyingDetails(request.identifyingDetails().trim());
        submission.setFoundLocation(request.foundLocation().trim());
        submission.setFoundDate(request.foundDate());
        submission.setFoundTime(request.foundTime());
        submission.setSelectedAdminId(request.selectedAdminId());
        submission.setStudentUserId(studentUserId);
        submission.setLostReportId(linkedReport != null ? linkedReport.getId() : null);
        submission.setSubmissionStatus(SubmissionStatus.SUBMITTED);
        submission.setInternalNotes("");
        submission.setRejectionReason("");
        submissions.saveAndFlush(submission);
        fileStorage.attach(null, submission.getId(), images, false);
        if (linkedReport != null) {
            LostReportMatch match = new LostReportMatch();
            match.setLostReportId(linkedReport.getId());
            match.setSubmissionId(submission.getId());
            match.setFinderStudentId(studentUserId);
            match.setSelectedAdminId(custodian.getId());
            match.setMatchStatus(MatchStatus.PENDING_RECEIPT);
            LostReportMatch savedMatch = lostReportMatches.saveAndFlush(match);

            linkedReport.setStatus(LostReportStatus.MATCH_REPORTED);
            linkedReport.setMatchedSubmissionId(submission.getId());
            lostReports.saveAndFlush(linkedReport);

            lostReportService.notify(
                    linkedReport.getStudentUserId(),
                    linkedReport,
                    savedMatch,
                    "MATCH_REPORTED",
                    "Possible match reported for " + linkedReport.getReportReference(),
                    "Good news! A student has reported a possible match for your lost item ("
                            + linkedReport.getItemName()
                            + ") and says it has been handed over to "
                            + custodian.getFullName()
                            + ". The administrator is yet to confirm physical receipt.",
                    custodian.getFullName(),
                    "",
                    MatchStatus.PENDING_RECEIPT.name());
            activity.log(
                    null,
                    "LOST_REPORT_MATCH_REPORTED",
                    "LOST_ITEM_REPORT",
                    linkedReport.getId(),
                    linkedReport.getReportReference()
                            + " linked to found submission "
                            + reference
                            + ".");
        }
        activity.log(
                null,
                "SUBMISSION_CREATED",
                "FOUND_ITEM_SUBMISSION",
                submission.getId(),
                reference + " submitted for physical receipt confirmation.");
        return Map.of(
                "id",
                submission.getId(),
                "submissionReference",
                reference,
                "message",
                "Your submission is waiting for the selected administrator to confirm physical"
                    + " receipt. It is not yet public.");
    }

    static String adminCode(Long id) {
        return "ADMIN-" + String.format("%04d", id == null ? 0 : id);
    }

    static String nvl(String value) {
        return value == null ? "" : value;
    }
}
