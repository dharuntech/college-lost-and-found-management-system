package com.college.lostfound.service;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.Requests;
import com.college.lostfound.entity.FoundItem;
import com.college.lostfound.entity.ReturnRecord;
import com.college.lostfound.entity.StorageLocation;
import com.college.lostfound.enums.ItemStatus;
import com.college.lostfound.enums.LostReportStatus;
import com.college.lostfound.enums.MatchStatus;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.FoundItemRepository;
import com.college.lostfound.repository.ItemImageRepository;
import com.college.lostfound.repository.LostItemReportRepository;
import com.college.lostfound.repository.LostReportMatchRepository;
import com.college.lostfound.repository.ReturnRecordRepository;

import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/** Inventory, custody, storage movement and physical return management. */
@Service
@lombok.RequiredArgsConstructor
public class InventoryService {

    private final JdbcTemplate jdbc;
    private final FoundItemRepository foundItems;
    private final ItemImageRepository itemImages;
    private final ReturnRecordRepository returnRecords;
    private final LostItemReportRepository lostReports;
    private final LostReportMatchRepository lostReportMatches;
    private final LostReportService lostReportService;
    private final FileStorageService fileStorage;
    private final ActivityLogService activityLogs;
    private final RegistrationService registration;
    private final Rules rules;

    private static final String ITEM_SELECT =
            "SELECT i.id AS id, i.item_code, i.source_submission_id, s.submission_reference,"
                + " i.item_name, i.category_id, c.category_name, i.brand, i.colour,"
                + " i.public_description, i.private_description, i.found_location,"
                + " DATE_FORMAT(i.found_date, '%Y-%m-%d') AS found_date, i.received_by_admin_id,"
                + " i.responsible_admin_id, u.full_name AS admin_name, receiver.full_name AS"
                + " received_by_name, i.storage_location_id, l.location_code, l.building AS"
                + " storage_building, l.floor AS storage_floor, l.room AS storage_room, l.cabinet"
                + " AS storage_cabinet, l.shelf AS storage_shelf, l.locker AS storage_locker, l.box"
                + " AS storage_box, i.status, i.received_at, i.published_at, i.returned_at,"
                + " i.created_at, i.updated_at, (SELECT COUNT(*) FROM item_images ii WHERE"
                + " ii.item_id = i.id) AS image_count, (SELECT ii.file_path FROM item_images ii"
                + " WHERE ii.item_id = i.id ORDER BY ii.id LIMIT 1) AS cover_image FROM found_items"
                + " i JOIN item_categories c ON c.id = i.category_id JOIN admin_users u ON u.id ="
                + " i.responsible_admin_id JOIN admin_users receiver ON"
                + " receiver.id=i.received_by_admin_id JOIN storage_locations l ON l.id ="
                + " i.storage_location_id LEFT JOIN found_item_submissions s ON s.id ="
                + " i.source_submission_id ";

    @Transactional(readOnly = true)
    public AdminViews.PageResult<AdminViews.ItemAdminView> list(
            int page,
            int size,
            String search,
            String itemCode,
            String status,
            Long categoryId,
            Long adminId,
            Long storageLocationId,
            String dateFrom,
            String dateTo,
            String sort,
            boolean inCustody) {
        Rules.dates(dateFrom, dateTo);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (inCustody) where.append(" AND i.status IN ('AVAILABLE','RECEIVED')");
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim() + "%";
            where.append(
                    " AND (i.item_name LIKE ? OR i.item_code LIKE ? OR i.found_location LIKE ? "
                            + "OR i.public_description LIKE ? OR i.brand LIKE ?)");
            for (int i = 0; i < 5; i++) {
                args.add(like);
            }
        }
        if (itemCode != null && !itemCode.isBlank()) {
            where.append(" AND i.item_code LIKE ?");
            args.add("%" + itemCode.trim() + "%");
        }
        if (status != null
                && List.of("RECEIVED", "AVAILABLE", "RETURNED", "ARCHIVED")
                        .contains(status.toUpperCase())) {
            where.append(" AND i.status = ?");
            args.add(status.toUpperCase());
        }
        if (categoryId != null) {
            where.append(" AND i.category_id = ?");
            args.add(categoryId);
        }
        if (adminId != null) {
            where.append(" AND i.responsible_admin_id = ?");
            args.add(adminId);
        }
        if (storageLocationId != null) {
            where.append(" AND i.storage_location_id = ?");
            args.add(storageLocationId);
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
                        ? " ORDER BY i.created_at ASC,i.id ASC"
                        : "code".equals(sort)
                                ? " ORDER BY i.item_code ASC"
                                : "name".equals(sort)
                                        ? " ORDER BY i.item_name ASC,i.id ASC"
                                        : " ORDER BY i.created_at DESC,i.id DESC";

        Long total =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM found_items i" + where, Long.class, args.toArray());
        List<Object> paged = new ArrayList<>(args);
        paged.add(size);
        paged.add((page - 1) * size);
        List<AdminViews.ItemAdminView> rows =
                jdbc.query(
                        ITEM_SELECT + where + orderBy + " LIMIT ? OFFSET ?",
                        new BeanPropertyRowMapper<>(AdminViews.ItemAdminView.class),
                        paged.toArray());
        rows.forEach(row -> row.setCoverImageUrl(SubmissionService.mediaUrl(row.getCoverImage())));
        return SubmissionService.page(rows, page, size, total);
    }

    @Transactional(readOnly = true)
    public AdminViews.ItemAdminView get(String idOrCode) {
        List<AdminViews.ItemAdminView> rows;
        if (idOrCode != null && idOrCode.matches("\\d+")) {
            rows =
                    jdbc.query(
                            ITEM_SELECT + " WHERE i.id = ?",
                            new BeanPropertyRowMapper<>(AdminViews.ItemAdminView.class),
                            Long.parseLong(idOrCode));
        } else {
            rows =
                    jdbc.query(
                            ITEM_SELECT + " WHERE i.item_code = ?",
                            new BeanPropertyRowMapper<>(AdminViews.ItemAdminView.class),
                            idOrCode == null ? "" : idOrCode.trim().toUpperCase());
        }
        if (rows.isEmpty()) {
            throw ApiException.notFound("Found item not found.");
        }
        AdminViews.ItemAdminView view = rows.get(0);
        view.setCoverImageUrl(SubmissionService.mediaUrl(view.getCoverImage()));
        view.setImages(
                itemImages.findByItemIdOrderByIdAsc(view.getId()).stream()
                        .map(SubmissionService::imageView)
                        .toList());
        view.setHistory(history(view.getId()));
        return view;
    }

    @Transactional(readOnly = true)
    public AdminViews.ItemHistoryView history(Long itemId) {
        AdminViews.ItemHistoryView history = new AdminViews.ItemHistoryView();
        history.setCustody(
                jdbc.query(
                        "SELECT cl.id, cl.action_type, cl.description, cl.event_timestamp,"
                            + " u.full_name AS performed_by, pl.location_code AS previous_location,"
                            + " nl.location_code AS new_location FROM custody_logs cl JOIN"
                            + " admin_users u ON u.id = cl.performed_by_admin_id LEFT JOIN"
                            + " storage_locations pl ON pl.id = cl.previous_location_id LEFT JOIN"
                            + " storage_locations nl ON nl.id = cl.new_location_id WHERE cl.item_id"
                            + " = ? ORDER BY cl.event_timestamp ASC, cl.id ASC",
                        new BeanPropertyRowMapper<>(AdminViews.CustodyView.class),
                        itemId));
        var returns =
                jdbc.query(
                        "SELECT r.id, r.item_id, r.receiving_person_name,"
                            + " r.receiving_register_number, r.receiving_department,"
                            + " r.receiving_phone, r.id_card_photo_path, r.qr_code_data,"
                            + " r.id_card_verified, r.handed_over_by_admin_id,"
                            + " DATE_FORMAT(r.handover_date, '%Y-%m-%d') AS handover_date,"
                            + " r.handover_time, r.notes, r.created_at, u.full_name AS"
                            + " handed_over_by_name FROM return_records r JOIN admin_users u ON"
                            + " u.id = r.handed_over_by_admin_id WHERE r.item_id = ? ORDER BY"
                            + " r.created_at DESC",
                        new BeanPropertyRowMapper<>(AdminViews.ReturnView.class), itemId);
        returns.forEach(
                r -> {
                    if (r.getIdCardPhotoPath() != null && !r.getIdCardPhotoPath().isBlank()) {
                        r.setIdCardPhotoUrl(
                                "/api/admin/items/return-id-card/" + r.getIdCardPhotoPath());
                    }
                });
        history.setReturns(returns);
        history.setActivity(
                jdbc.query(
                        "SELECT a.id, a.admin_user_id, COALESCE(u.full_name, 'Public submission')"
                            + " AS admin_name, a.action_type, a.entity_type, a.entity_id,"
                            + " a.description, a.timestamp FROM activity_logs a LEFT JOIN"
                            + " admin_users u ON u.id = a.admin_user_id WHERE a.entity_type ="
                            + " 'FOUND_ITEM' AND a.entity_id = ? ORDER BY a.timestamp DESC LIMIT"
                            + " 30",
                        new BeanPropertyRowMapper<>(AdminViews.ActivityView.class),
                        String.valueOf(itemId)));
        return history;
    }

    private FoundItem editable(Long id) {
        var item =
                foundItems
                        .lockById(id)
                        .orElseThrow(() -> ApiException.notFound("Found item not found."));
        if (item.getStatus() == ItemStatus.RETURNED || item.getStatus() == ItemStatus.ARCHIVED) {
            throw ApiException.conflict("Returned and archived item records are read-only.");
        }
        return item;
    }

    @Transactional
    public AdminViews.ItemAdminView create(
            Long actor, Requests.ItemRequest input, List<MultipartFile> files) {
        FoundItem item = registration.register(actor, input, null, files);
        return get(item.getId().toString());
    }

    @Transactional
    public AdminViews.ItemAdminView update(Long actor, Long id, Requests.ItemRequest request) {
        FoundItem item = editable(id);
        if (request.foundDate().isAfter(item.getReceivedAt().toLocalDate())) {
            throw ApiException.badRequest("The found date must not be after the receipt date.");
        }
        if (!item.getCategoryId().equals(request.categoryId()))
            rules.activeCategory(request.categoryId());
        var contact = rules.custodian(request.receivedByAdminId());
        if (!item.getResponsibleAdminId().equals(contact.getId())) {
            registration.log(
                    item,
                    actor,
                    "RESPONSIBILITY_REASSIGNED",
                    null,
                    null,
                    "Responsibility transferred from administrator #"
                            + item.getResponsibleAdminId()
                            + " to #"
                            + contact.getId()
                            + " ("
                            + contact.getFullName()
                            + ").");
        }
        if (!item.getStorageLocationId().equals(request.storageLocationId())) {
            moveTo(item, actor, request.storageLocationId(), "Changed on the item record.");
        }
        RegistrationService.applyDetails(item, request);
        foundItems.saveAndFlush(item);
        activityLogs.log(
                actor,
                "INVENTORY_EDITED",
                "FOUND_ITEM",
                id,
                item.getItemCode() + " record updated.");
        return get(id.toString());
    }

    @Transactional
    public AdminViews.ItemAdminView changeStatus(Long actor, Long id, String action) {
        var item = editable(id);
        switch (action) {
            case "publish" -> registration.publish(item, actor);
            case "unpublish" -> {
                if (item.getStatus() != ItemStatus.AVAILABLE)
                    throw ApiException.conflict("Only a published listing can be removed.");
                item.setStatus(ItemStatus.RECEIVED);
                registration.log(
                        item, actor, "ITEM_UNPUBLISHED", null, null, "Removed from public search.");
            }
            case "archive" -> {
                logRemoval(item, actor);
                item.setStatus(ItemStatus.ARCHIVED);
                registration.log(
                        item, actor, "ITEM_ARCHIVED", null, null, "Archived; record retained.");
            }
            default -> throw ApiException.badRequest("Unknown inventory action.");
        }
        foundItems.saveAndFlush(item);
        return get(id.toString());
    }

    private void logRemoval(FoundItem item, Long actor) {
        if (item.getStatus() == ItemStatus.AVAILABLE) {
            activityLogs.log(
                    actor,
                    "ITEM_UNPUBLISHED",
                    "FOUND_ITEM",
                    item.getId(),
                    item.getItemCode() + " removed from public search.");
        }
    }

    private void moveTo(FoundItem item, Long actor, Long next, String note) {
        Long previous = item.getStorageLocationId();
        if (previous.equals(next))
            throw ApiException.badRequest("Choose a different storage location.");
        StorageLocation location = rules.activeStorage(next);
        item.setStorageLocationId(next);
        registration.log(
                item,
                actor,
                "STORAGE_MOVED",
                previous,
                next,
                ("Moved to " + location.getLocationCode() + ". " + PublicService.nvl(note)).trim());
    }

    @Transactional
    public AdminViews.ItemAdminView move(Long actor, Long id, Requests.MoveRequest input) {
        var item = editable(id);
        moveTo(item, actor, input.storageLocationId(), input.description());
        foundItems.saveAndFlush(item);
        return get(id.toString());
    }

    @Transactional
    public AdminViews.ReturnResult markReturned(
            Long actor, Long id, Requests.ReturnItemRequest request) {
        return markReturned(actor, id, request, null);
    }

    @Transactional
    public AdminViews.ReturnResult markReturned(
            Long actor, Long id, Requests.ReturnItemRequest request, MultipartFile idCardPhoto) {
        var item = editable(id);
        boolean hasPhoto = idCardPhoto != null && !idCardPhoto.isEmpty();
        String qr = PublicService.nvl(request.qrCodeData()).trim();
        boolean verified = Boolean.TRUE.equals(request.idCardVerified());
        if (!hasPhoto && qr.isEmpty() && !verified) {
            throw ApiException.badRequest(
                    "Upload an ID card photo, scan a QR code, or confirm physical ID card"
                        + " verification.");
        }
        var actual =
                Rules.handover(
                        request.handoverConfirmed(),
                        request.handoverDate()
                                .atTime(java.time.LocalTime.parse(request.handoverTime())),
                        item.getReceivedAt());
        var handingOfficer = rules.activeAdmin(request.handedOverByAdminId());
        String idCardPhotoPath = fileStorage.storeReturnIdCard(idCardPhoto);
        ReturnRecord record = new ReturnRecord();
        record.setItemId(id);
        record.setReceivingPersonName(request.receivingPersonName().trim());
        record.setReceivingRegisterNumber(
                PublicService.nvl(request.receivingRegisterNumber()).trim());
        record.setReceivingDepartment(PublicService.nvl(request.receivingDepartment()).trim());
        record.setReceivingPhone(PublicService.nvl(request.receivingPhone()).trim());
        record.setIdCardPhotoPath(idCardPhotoPath);
        record.setQrCodeData(qr);
        record.setIdCardVerified(verified || hasPhoto || !qr.isEmpty());
        record.setHandedOverByAdminId(handingOfficer.getId());
        record.setHandoverDate(request.handoverDate());
        record.setHandoverTime(request.handoverTime());
        record.setNotes(PublicService.nvl(request.notes()).trim());
        returnRecords.saveAndFlush(record);
        logRemoval(item, actor);
        item.setStatus(ItemStatus.RETURNED);
        item.setReturnedAt(actual);
        foundItems.saveAndFlush(item);
        var linkedMatch = lostReportMatches.findByFoundItemId(item.getId()).orElse(null);
        if (linkedMatch != null) {
            linkedMatch.setMatchStatus(MatchStatus.RETURNED);
            lostReportMatches.saveAndFlush(linkedMatch);
            var report = lostReports.lockById(linkedMatch.getLostReportId()).orElse(null);
            if (report != null) {
                report.setStatus(LostReportStatus.RETURNED);
                lostReports.saveAndFlush(report);
                lostReportService.notify(
                        report.getStudentUserId(),
                        report,
                        linkedMatch,
                        "ITEM_RETURNED",
                        "Item returned (" + item.getItemCode() + ")",
                        "Your lost item ("
                                + report.getItemName()
                                + ", "
                                + item.getItemCode()
                                + ") has been physically handed over by "
                                + handingOfficer.getFullName()
                                + " and marked as returned.",
                        handingOfficer.getFullName(),
                        item.getItemCode(),
                        MatchStatus.RETURNED.name());
                activityLogs.log(
                        actor,
                        "LOST_REPORT_RETURNED",
                        "LOST_ITEM_REPORT",
                        report.getId(),
                        report.getReportReference()
                                + " marked RETURNED via "
                                + item.getItemCode()
                                + ".");
            }
        }
        registration.log(
                item,
                actor,
                "ITEM_RETURNED",
                item.getStorageLocationId(),
                null,
                "Physical handover by "
                        + handingOfficer.getFullName()
                        + " at "
                        + actual
                        + ". Return record #"
                        + record.getId()
                        + ".");
        var result = new AdminViews.ReturnResult();
        result.setItemId(id);
        result.setItemCode(item.getItemCode());
        result.setStatus(item.getStatus().name());
        return result;
    }

    @Transactional(readOnly = true)
    public byte[] readReturnIdCard(String filename) {
        return fileStorage.readReturnIdCard(filename);
    }

    @Transactional
    public AdminViews.ItemAdminView addImages(
            Long actor, Long id, List<MultipartFile> files, Long replaceId) {
        var item = editable(id);
        if (replaceId != null) fileStorage.detach(id, replaceId, true);
        fileStorage.attach(id, null, files, replaceId != null);
        activityLogs.log(
                actor,
                replaceId == null ? "ITEM_IMAGE_ADDED" : "ITEM_IMAGE_REPLACED",
                "FOUND_ITEM",
                id,
                item.getItemCode() + " photographs updated.");
        return get(id.toString());
    }

    @Transactional
    public AdminViews.ItemAdminView deleteImage(Long actor, Long id, Long imageId) {
        var item = editable(id);
        fileStorage.detach(id, imageId, false);
        activityLogs.log(
                actor,
                "ITEM_IMAGE_REMOVED",
                "FOUND_ITEM",
                id,
                "Photo removed from " + item.getItemCode() + ".");
        return get(id.toString());
    }
}
