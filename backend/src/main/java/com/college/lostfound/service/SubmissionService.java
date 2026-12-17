package com.college.lostfound.service;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.Requests;
import com.college.lostfound.entity.FoundItem;
import com.college.lostfound.entity.FoundItemSubmission;
import com.college.lostfound.entity.ItemImage;
import com.college.lostfound.enums.LostReportStatus;
import com.college.lostfound.enums.MatchStatus;
import com.college.lostfound.enums.SubmissionStatus;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.FoundItemRepository;
import com.college.lostfound.repository.FoundItemSubmissionRepository;
import com.college.lostfound.repository.ItemImageRepository;
import com.college.lostfound.repository.LostItemReportRepository;
import com.college.lostfound.repository.LostReportMatchRepository;

import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Administrative handling of found-item submissions, including physical receipt confirmation. */
@Service
@lombok.RequiredArgsConstructor
public class SubmissionService {

    private final JdbcTemplate jdbc;
    private final FoundItemSubmissionRepository submissions;
    private final FoundItemRepository foundItems;
    private final ItemImageRepository itemImages;
    private final RegistrationService registration;
    private final ActivityLogService activityLogs;
    private final LostItemReportRepository lostReports;
    private final LostReportMatchRepository lostReportMatches;
    private final LostReportService lostReportService;
    private final Rules rules;

    private static final String SUBMISSION_SELECT =
            "SELECT s.id AS id, s.submission_reference, s.finder_name, s.finder_register_number,"
                + " s.finder_department, s.finder_phone, s.item_name, s.category_id, s.brand,"
                + " s.colour, s.description, s.identifying_details, s.found_location,"
                + " DATE_FORMAT(s.found_date, '%Y-%m-%d') AS found_date, s.found_time,"
                + " s.selected_admin_id, s.lost_report_id, s.submission_status AS status, s.internal_notes,"
                + " s.rejection_reason, s.submitted_at, s.received_confirmation_at,"
                + " c.category_name, u.full_name AS admin_name, u.active AS admin_active, (SELECT"
                + " COUNT(*) FROM item_images ii WHERE ii.submission_id = s.id) AS image_count,"
                + " (SELECT ii.file_path FROM item_images ii WHERE ii.submission_id = s.id ORDER BY"
                + " ii.id LIMIT 1) AS cover_image, (SELECT i.id FROM found_items i WHERE"
                + " i.source_submission_id = s.id LIMIT 1) AS item_id, (SELECT i.item_code FROM"
                + " found_items i WHERE i.source_submission_id = s.id LIMIT 1) AS item_code FROM"
                + " found_item_submissions s JOIN item_categories c ON c.id = s.category_id JOIN"
                + " admin_users u ON u.id = s.selected_admin_id ";

    @Transactional(readOnly = true)
    public AdminViews.PageResult<AdminViews.SubmissionView> list(
            int page, int size, String status, String search, Long selectedAdminId) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (selectedAdminId != null) {
            where.append(" AND s.selected_admin_id=?");
            args.add(selectedAdminId);
        }
        if (status != null
                && List.of("SUBMITTED", "CONFIRMED", "REJECTED").contains(status.toUpperCase())) {
            where.append(" AND s.submission_status = ?");
            args.add(status.toUpperCase());
        }
        if (search != null && !search.isBlank()) {
            where.append(
                    " AND (s.item_name LIKE ? OR s.submission_reference LIKE ? OR s.finder_name"
                        + " LIKE ? OR s.found_location LIKE ?)");
            String like = "%" + search.trim() + "%";
            for (int i = 0; i < 4; i++) {
                args.add(like);
            }
        }
        Long total =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM found_item_submissions s" + where,
                        Long.class,
                        args.toArray());
        List<Object> paged = new ArrayList<>(args);
        paged.add(size);
        paged.add((page - 1) * size);
        List<AdminViews.SubmissionView> rows =
                jdbc.query(
                        SUBMISSION_SELECT
                                + where
                                + " ORDER BY s.submitted_at DESC, s.id DESC LIMIT ? OFFSET ?",
                        new BeanPropertyRowMapper<>(AdminViews.SubmissionView.class),
                        paged.toArray());
        rows.forEach(this::decorate);
        return page(rows, page, size, total);
    }

    @Transactional(readOnly = true)
    public AdminViews.SubmissionView get(Long id) {
        List<AdminViews.SubmissionView> rows =
                jdbc.query(
                        SUBMISSION_SELECT + " WHERE s.id = ?",
                        new BeanPropertyRowMapper<>(AdminViews.SubmissionView.class),
                        id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Submission not found.");
        }
        AdminViews.SubmissionView view = rows.get(0);
        decorate(view);
        view.setImages(
                itemImages.findBySubmissionIdOrderByIdAsc(id).stream()
                        .map(SubmissionService::imageView)
                        .toList());
        if (view.getLostReportId() != null) {
            List<AdminViews.LinkedLostReportView> linked =
                    jdbc.query(
                            "SELECT lr.id AS report_id, lr.report_reference, lr.item_name,"
                                + " c.category_name, lr.description, lr.lost_location,"
                                + " DATE_FORMAT(lr.lost_date, '%Y-%m-%d') AS lost_date,"
                                + " lr.lost_time, lr.private_identifying_details,"
                                + " su.full_name AS owner_name, su.student_reference AS"
                                + " owner_reference, lr.status, CASE WHEN lr.photo_path <> ''"
                                + " THEN CONCAT('/api/media/lost-report/', lr.photo_path) ELSE ''"
                                + " END AS photo_url FROM lost_item_reports lr JOIN"
                                + " item_categories c ON c.id = lr.category_id JOIN"
                                + " student_users su ON su.id = lr.student_user_id WHERE lr.id ="
                                + " ?",
                            new BeanPropertyRowMapper<>(AdminViews.LinkedLostReportView.class),
                            view.getLostReportId());
            if (!linked.isEmpty()) view.setLinkedLostReport(linked.get(0));
        }
        return view;
    }

    private void decorate(AdminViews.SubmissionView view) {
        view.setCoverImageUrl(
                view.getCoverImage() == null ? null : "/api/media/" + view.getCoverImage());
        if (view.getAdminActive() == null) {
            view.setAdminActive(Boolean.TRUE);
        }
    }

    static AdminViews.ImageAdminView imageView(ItemImage image) {
        AdminViews.ImageAdminView view = new AdminViews.ImageAdminView();
        view.setId(image.getId());
        view.setFilePath(image.getFilePath());
        view.setUrl("/api/media/" + image.getFilePath());
        view.setOriginalFilename(image.getOriginalFilename());
        view.setFileSize(image.getFileSize());
        return view;
    }

    @Transactional
    public AdminViews.SubmissionView update(
            Long adminId, Long id, Requests.SubmissionUpdateRequest request) {
        FoundItemSubmission submission = pending(id);
        rules.activeCategory(request.categoryId());
        rules.custodian(request.selectedAdminId());
        Long previous = submission.getSelectedAdminId();
        if (!previous.equals(request.selectedAdminId())) {
            activityLogs.log(
                    adminId,
                    "SUBMISSION_REASSIGNED",
                    "FOUND_ITEM_SUBMISSION",
                    id,
                    submission.getSubmissionReference()
                            + " recipient corrected from #"
                            + previous
                            + " to #"
                            + request.selectedAdminId()
                            + ".");
        }
        if (request.identifyingDetails() != null)
            submission.setIdentifyingDetails(request.identifyingDetails().trim());
        submission.setItemName(request.itemName().trim());
        submission.setCategoryId(request.categoryId());
        submission.setBrand(PublicService.nvl(request.brand()).trim());
        submission.setColour(PublicService.nvl(request.colour()).trim());
        submission.setDescription(request.description().trim());
        submission.setFoundLocation(request.foundLocation().trim());
        submission.setFoundDate(request.foundDate());
        submission.setFoundTime(PublicService.nvl(request.foundTime()).trim());
        submission.setSelectedAdminId(request.selectedAdminId());
        submission.setInternalNotes(PublicService.nvl(request.internalNotes()));
        if (request.finderName() != null && !request.finderName().isBlank()) {
            submission.setFinderName(request.finderName().trim());
        }
        submissions.saveAndFlush(submission);
        activityLogs.log(
                adminId,
                "SUBMISSION_UPDATED",
                "FOUND_ITEM_SUBMISSION",
                id,
                "Submission #" + id + " details updated.");
        return get(id);
    }

    private FoundItemSubmission pending(Long id) {
        FoundItemSubmission submission =
                submissions
                        .lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Submission not found."));
        if (submission.getSubmissionStatus() != SubmissionStatus.SUBMITTED) {
            throw ApiException.conflict(
                    "This submission is already "
                            + submission.getSubmissionStatus().name().toLowerCase()
                            + ".");
        }
        return submission;
    }

    @Transactional
    public AdminViews.AdminRegistrationResult confirmReceipt(
            Long actor, Long id, Requests.ConfirmReceiptRequest input) {
        FoundItemSubmission s = pending(id);
        if (foundItems.findBySourceSubmissionId(id).isPresent())
            throw ApiException.conflict("Submission already registered.");
        Requests.ItemRequest draft =
                new Requests.ItemRequest(
                        s.getItemName(),
                        s.getCategoryId(),
                        s.getBrand(),
                        s.getColour(),
                        input.publicDescription(),
                        input.privateDescription(),
                        s.getFoundLocation(),
                        s.getFoundDate(),
                        input.receivedByAdminId(),
                        input.storageLocationId(),
                        input.receivedAt(),
                        input.receiptConfirmed(),
                        input.publish());
        FoundItem item = registration.register(actor, draft, s, null);
        s.setSubmissionStatus(SubmissionStatus.CONFIRMED);
        s.setReceivedConfirmationAt(LocalDateTime.now());
        s.setInternalNotes(
                (PublicService.nvl(s.getInternalNotes())
                                + "\n"
                                + PublicService.nvl(input.receiptNote()))
                        .trim());
        submissions.saveAndFlush(s);
        if (s.getLostReportId() != null) {
            var report = lostReports.lockById(s.getLostReportId()).orElse(null);
            var match = lostReportMatches.findBySubmissionId(s.getId()).orElse(null);
            if (report != null) {
                report.setStatus(LostReportStatus.READY_FOR_COLLECTION);
                report.setMatchedItemId(item.getId());
                lostReports.saveAndFlush(report);
                if (match != null) {
                    match.setMatchStatus(MatchStatus.CONFIRMED);
                    match.setFoundItemId(item.getId());
                    lostReportMatches.saveAndFlush(match);
                }
                var responsibleAdmin = rules.activeAdmin(item.getResponsibleAdminId());
                lostReportService.notify(
                        report.getStudentUserId(),
                        report,
                        match,
                        "RECEIPT_CONFIRMED",
                        "Item received by "
                                + responsibleAdmin.getFullName()
                                + " ("
                                + item.getItemCode()
                                + ")",
                        "Your lost item has been received and registered by "
                                + responsibleAdmin.getFullName()
                                + ". You can now visit the administrator's office to retrieve"
                                + " your item. Your Item Reference is "
                                + item.getItemCode()
                                + ".",
                        responsibleAdmin.getFullName(),
                        item.getItemCode(),
                        MatchStatus.CONFIRMED.name());
                activityLogs.log(
                        actor,
                        "LOST_REPORT_MATCH_CONFIRMED",
                        "LOST_ITEM_REPORT",
                        report.getId(),
                        report.getReportReference()
                                + " confirmed and linked to "
                                + item.getItemCode()
                                + ".");
            }
        }
        activityLogs.log(
                actor,
                "SUBMISSION_CONFIRMED",
                "FOUND_ITEM_SUBMISSION",
                id,
                s.getSubmissionReference()
                        + " confirmed and linked to "
                        + item.getItemCode()
                        + ".");
        var result = new AdminViews.AdminRegistrationResult();
        result.setItemId(item.getId());
        result.setItemCode(item.getItemCode());
        result.setStatus(item.getStatus().name());
        return result;
    }

    @Transactional
    public AdminViews.SubmissionView reject(Long adminId, Long id, Requests.RejectRequest request) {
        FoundItemSubmission submission = pending(id);
        if (request.reason().trim().length() < 4)
            throw ApiException.badRequest("Please give a reason for rejection.");
        submission.setSubmissionStatus(SubmissionStatus.REJECTED);
        submission.setRejectionReason(request.reason().trim());
        submissions.saveAndFlush(submission);
        if (submission.getLostReportId() != null) {
            var report = lostReports.lockById(submission.getLostReportId()).orElse(null);
            var match = lostReportMatches.findBySubmissionId(submission.getId()).orElse(null);
            if (match != null) {
                match.setMatchStatus(MatchStatus.REJECTED);
                match.setAdminNotes(request.reason().trim());
                lostReportMatches.saveAndFlush(match);
            }
            if (report != null) {
                if (report.getStatus() == LostReportStatus.MATCH_REPORTED) {
                    report.setStatus(LostReportStatus.OPEN);
                    report.setMatchedSubmissionId(null);
                    lostReports.saveAndFlush(report);
                }
                lostReportService.notify(
                        report.getStudentUserId(),
                        report,
                        match,
                        "MATCH_REJECTED",
                        "Reported match could not be confirmed ("
                                + report.getReportReference()
                                + ")",
                        "The administrator reviewed the reported match for your lost item ("
                                + report.getItemName()
                                + ") and could not confirm physical receipt. Your lost report"
                                + " has been reopened for other possible matches.",
                        "",
                        "",
                        MatchStatus.REJECTED.name());
                activityLogs.log(
                        adminId,
                        "LOST_REPORT_MATCH_REJECTED",
                        "LOST_ITEM_REPORT",
                        report.getId(),
                        report.getReportReference()
                                + " match rejected; report reopened.");
            }
        }
        activityLogs.log(
                adminId,
                "SUBMISSION_REJECTED",
                "FOUND_ITEM_SUBMISSION",
                id,
                "Submission "
                        + submission.getSubmissionReference()
                        + " rejected: "
                        + request.reason().trim());
        return get(id);
    }

    static <T> AdminViews.PageResult<T> page(List<T> items, int page, int size, Long total) {
        AdminViews.PageResult<T> result = new AdminViews.PageResult<>();
        result.setItems(items);
        result.setPage(page);
        result.setPageSize(size);
        result.setTotal(total == null ? 0 : total);
        result.setTotalPages(
                (int) Math.max(1, Math.ceil((total == null ? 0 : total) / (double) size)));
        return result;
    }

    static String mediaUrl(String filePath) {
        return filePath == null ? null : "/api/media/" + filePath;
    }
}
