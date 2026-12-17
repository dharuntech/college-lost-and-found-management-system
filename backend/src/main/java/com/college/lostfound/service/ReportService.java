package com.college.lostfound.service;

import com.college.lostfound.dto.AdminViews;

import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Dashboard statistics, administrative reports, CSV exports and the activity log. */
@Service
public class ReportService {

    private final JdbcTemplate jdbc;

    public ReportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalSubmissions", count("SELECT COUNT(*) FROM found_item_submissions"));
        stats.put(
                "pendingConfirmations",
                count(
                        "SELECT COUNT(*) FROM found_item_submissions WHERE submission_status ="
                            + " 'SUBMITTED'"));
        stats.put(
                "rejectedSubmissions",
                count(
                        "SELECT COUNT(*) FROM found_item_submissions WHERE submission_status ="
                            + " 'REJECTED'"));
        stats.put("totalItemsReceived", count("SELECT COUNT(*) FROM found_items"));
        stats.put(
                "receivedNotPublished",
                count("SELECT COUNT(*) FROM found_items WHERE status = 'RECEIVED'"));
        stats.put(
                "availableItems",
                count("SELECT COUNT(*) FROM found_items WHERE status = 'AVAILABLE'"));
        stats.put(
                "returnedItems",
                count("SELECT COUNT(*) FROM found_items WHERE status = 'RETURNED'"));
        stats.put(
                "archivedItems",
                count("SELECT COUNT(*) FROM found_items WHERE status = 'ARCHIVED'"));
        stats.put("totalAdmins", count("SELECT COUNT(*) FROM admin_users"));
        stats.put("activeAdmins", count("SELECT COUNT(*) FROM admin_users WHERE active = 1"));
        stats.put("totalLocations", count("SELECT COUNT(*) FROM storage_locations"));
        stats.put(
                "activeLocations",
                count("SELECT COUNT(*) FROM storage_locations WHERE active = 1"));
        stats.put(
                "activeCategories", count("SELECT COUNT(*) FROM item_categories WHERE active = 1"));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("stats", stats);
        response.put(
                "recentSubmissions",
                withCover(
                        jdbc.query(
                                "SELECT s.id, s.submission_reference, s.item_name, s.submitted_at,"
                                    + " s.submission_status AS status, c.category_name, u.full_name"
                                    + " AS admin_name, (SELECT ii.file_path FROM item_images ii"
                                    + " WHERE ii.submission_id = s.id ORDER BY ii.id LIMIT 1) AS"
                                    + " cover_image FROM found_item_submissions s JOIN"
                                    + " item_categories c ON c.id = s.category_id JOIN admin_users"
                                    + " u ON u.id = s.selected_admin_id ORDER BY s.submitted_at"
                                    + " DESC LIMIT 5",
                                new BeanPropertyRowMapper<>(AdminViews.SubmissionView.class))));
        response.put(
                "pendingConfirmations",
                withCover(
                        jdbc.query(
                                "SELECT s.id, s.submission_reference, s.item_name, s.submitted_at,"
                                    + " u.full_name AS admin_name, (SELECT ii.file_path FROM"
                                    + " item_images ii WHERE ii.submission_id = s.id ORDER BY ii.id"
                                    + " LIMIT 1) AS cover_image FROM found_item_submissions s JOIN"
                                    + " admin_users u ON u.id = s.selected_admin_id WHERE"
                                    + " s.submission_status = 'SUBMITTED' ORDER BY s.submitted_at"
                                    + " ASC LIMIT 5",
                                new BeanPropertyRowMapper<>(AdminViews.SubmissionView.class))));
        response.put(
                "recentlyRegistered",
                withCover(
                        jdbc.query(
                                "SELECT i.id, i.item_code, i.item_name, i.status, i.received_at,"
                                    + " u.full_name AS admin_name, (SELECT ii.file_path FROM"
                                    + " item_images ii WHERE ii.item_id = i.id ORDER BY ii.id LIMIT"
                                    + " 1) AS cover_image FROM found_items i JOIN admin_users u ON"
                                    + " u.id = i.responsible_admin_id ORDER BY i.created_at DESC"
                                    + " LIMIT 5",
                                new BeanPropertyRowMapper<>(AdminViews.ItemAdminView.class))));
        response.put(
                "recentlyReturned",
                jdbc.query(
                        "SELECT r.id, r.item_id, i.item_code, i.item_name, r.receiving_person_name,"
                            + " DATE_FORMAT(r.handover_date, '%Y-%m-%d') AS handover_date,"
                            + " r.handover_time, u.full_name AS handed_over_by_name FROM"
                            + " return_records r JOIN found_items i ON i.id = r.item_id JOIN"
                            + " admin_users u ON u.id = r.handed_over_by_admin_id ORDER BY"
                            + " r.created_at DESC LIMIT 5",
                        new BeanPropertyRowMapper<>(AdminViews.ReturnView.class)));
        response.put(
                "byCategory",
                jdbc.queryForList(
                        "SELECT c.category_name AS categoryName, COUNT(i.id) AS count FROM"
                            + " item_categories c LEFT JOIN found_items i ON i.category_id = c.id"
                            + " GROUP BY c.category_name ORDER BY count DESC, c.category_name"
                            + " ASC"));
        response.put(
                "statusDistribution",
                jdbc.queryForList(
                        "SELECT status, COUNT(*) AS count FROM found_items GROUP BY status ORDER BY"
                            + " status"));
        response.put(
                "storageOccupancy",
                jdbc.queryForList(
                        "SELECT l.location_code AS locationCode, l.building, l.room, l.cabinet,"
                            + " l.active, (SELECT COUNT(*) FROM found_items i WHERE"
                            + " i.storage_location_id = l.id AND i.status IN"
                            + " ('RECEIVED','AVAILABLE','ARCHIVED')) AS itemCount FROM"
                            + " storage_locations l ORDER BY l.location_code"));
        response.put(
                "recentActivity",
                jdbc.query(
                        "SELECT a.id, a.action_type, a.entity_type, a.entity_id, a.description,"
                            + " a.timestamp, u.full_name AS admin_name FROM activity_logs a LEFT"
                            + " JOIN admin_users u ON u.id = a.admin_user_id ORDER BY a.timestamp"
                            + " DESC LIMIT 8",
                        new BeanPropertyRowMapper<>(AdminViews.ActivityView.class)));
        return response;
    }

    private List<Object> withCover(List<?> rows) {
        List<Object> converted = new ArrayList<>();
        for (Object row : rows) {
            if (row instanceof AdminViews.SubmissionView submission) {
                submission.setCoverImageUrl(SubmissionService.mediaUrl(submission.getCoverImage()));
            } else if (row instanceof AdminViews.ItemAdminView item) {
                item.setCoverImageUrl(SubmissionService.mediaUrl(item.getCoverImage()));
            }
            converted.add(row);
        }
        return converted;
    }

    private String filterSql(String from, String to, Long categoryId, List<Object> args) {
        Rules.dates(from, to);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (from != null && from.matches("\\d{4}-\\d{2}-\\d{2}")) {
            where.append(" AND i.received_at >= ?");
            args.add(from + " 00:00:00");
        }
        if (to != null && to.matches("\\d{4}-\\d{2}-\\d{2}")) {
            where.append(" AND i.received_at < DATE_ADD(?, INTERVAL 1 DAY)");
            args.add(to + " 00:00:00");
        }
        if (categoryId != null) {
            where.append(" AND i.category_id = ?");
            args.add(categoryId);
        }
        return where.toString();
    }

    /** Return register used by the administrative Item Return Management page. */
    @Transactional(readOnly = true)
    public AdminViews.PageResult<AdminViews.ReturnView> listReturns(
            int page, int size, String search) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim() + "%";
            where.append(
                    " AND (i.item_code LIKE ? OR i.item_name LIKE ? OR r.receiving_person_name LIKE"
                        + " ?)");
            args.add(like);
            args.add(like);
            args.add(like);
        }
        Long total =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM return_records r "
                                + "JOIN found_items i ON i.id = r.item_id"
                                + where,
                        Long.class,
                        args.toArray());
        List<Object> paged = new ArrayList<>(args);
        paged.add(size);
        paged.add((page - 1) * size);
        List<AdminViews.ReturnView> rows =
                jdbc.query(
                        "SELECT r.id, r.item_id, i.item_code, i.item_name, c.category_name,"
                            + " r.receiving_person_name, r.receiving_register_number,"
                            + " r.receiving_department, r.receiving_phone, r.id_card_photo_path,"
                            + " r.qr_code_data, r.id_card_verified,"
                            + " r.handed_over_by_admin_id, DATE_FORMAT(r.handover_date, '%Y-%m-%d')"
                            + " AS handover_date, r.handover_time, r.notes, r.created_at,"
                            + " u.full_name AS handed_over_by_name, DATE_FORMAT(i.found_date,"
                            + " '%Y-%m-%d') AS found_date, i.found_location, (SELECT ii.file_path"
                            + " FROM item_images ii WHERE ii.item_id = i.id ORDER BY ii.id LIMIT 1)"
                            + " AS cover_image FROM return_records r JOIN found_items i ON i.id ="
                            + " r.item_id JOIN admin_users u ON u.id = r.handed_over_by_admin_id"
                            + " JOIN item_categories c ON c.id = i.category_id"
                                + where
                                + " ORDER BY r.created_at DESC LIMIT ? OFFSET ?",
                        new BeanPropertyRowMapper<>(AdminViews.ReturnView.class),
                        paged.toArray());
        rows.forEach(
                row -> {
                    row.setCoverImageUrl(SubmissionService.mediaUrl(row.getCoverImage()));
                    if (row.getIdCardPhotoPath() != null && !row.getIdCardPhotoPath().isBlank()) {
                        row.setIdCardPhotoUrl(
                                "/api/admin/items/return-id-card/" + row.getIdCardPhotoPath());
                    }
                });
        return SubmissionService.page(rows, page, size, total);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> reportsSummary(String from, String to, Long categoryId) {
        List<Object> args = new ArrayList<>();
        String where = filterSql(from, to, categoryId, args);

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("totalReceived", scalar("SELECT COUNT(*) FROM found_items i" + where, args));
        totals.put(
                "totalAvailable",
                scalar(
                        "SELECT COUNT(*) FROM found_items i"
                                + where
                                + " AND i.status = 'AVAILABLE'",
                        args));
        String byHandover = where.replace("i.received_at", "r.handover_date");
        totals.put(
                "totalReturned",
                scalar(
                        "SELECT COUNT(*) FROM return_records r JOIN found_items i ON i.id=r.item_id"
                                + byHandover,
                        args));
        totals.put(
                "totalArchived",
                scalar(
                        "SELECT COUNT(*) FROM found_items i" + where + " AND i.status = 'ARCHIVED'",
                        args));
        totals.put(
                "awaitingPublication",
                scalar(
                        "SELECT COUNT(*) FROM found_items i" + where + " AND i.status = 'RECEIVED'",
                        args));
        totals.put(
                "totalUnclaimed",
                scalar(
                        "SELECT COUNT(*) FROM found_items i"
                                + where
                                + " AND i.status IN ('RECEIVED','AVAILABLE')",
                        args));

        List<Map<String, Object>> monthlyReceived =
                jdbc.queryForList(
                        "SELECT DATE_FORMAT(i.received_at, '%Y-%m') AS month, COUNT(*) AS count"
                            + " FROM found_items i"
                                + where
                                + " GROUP BY 1 ORDER BY 1",
                        args.toArray());
        List<Map<String, Object>> monthlyReturned =
                jdbc.queryForList(
                        "SELECT DATE_FORMAT(r.handover_date, '%Y-%m') AS month, COUNT(*) AS count"
                            + " FROM return_records r JOIN found_items i ON i.id = r.item_id"
                                + byHandover
                                + " GROUP BY 1 ORDER BY 1",
                        args.toArray());
        List<Map<String, Object>> byCategory =
                jdbc.queryForList(
                        "SELECT c.category_name AS categoryName, COUNT(i.id) AS count FROM"
                            + " item_categories c LEFT JOIN found_items i ON i.category_id = c.id"
                                + where.replace("WHERE 1 = 1", "AND 1 = 1")
                                + " GROUP BY c.category_name ORDER BY count DESC, c.category_name"
                                + " ASC",
                        args.toArray());
        List<Map<String, Object>> byAdmin =
                jdbc.queryForList(
                        "SELECT u.full_name AS adminName, COUNT(i.id) AS count FROM admin_users u "
                                + "LEFT JOIN found_items i ON i.responsible_admin_id = u.id"
                                + where.replace("WHERE 1 = 1", "AND 1 = 1")
                                + " GROUP BY u.id, u.full_name ORDER BY count DESC, u.full_name"
                                + " ASC",
                        args.toArray());
        List<Map<String, Object>> byStorage =
                jdbc.queryForList(
                        "SELECT l.location_code AS locationCode, l.building AS building,"
                            + " COUNT(i.id) AS count FROM storage_locations l LEFT JOIN found_items"
                            + " i ON i.storage_location_id = l.id"
                                + where.replace("WHERE 1 = 1", "AND 1 = 1")
                                + " GROUP BY l.location_code, l.building ORDER BY count DESC,"
                                + " l.location_code ASC",
                        args.toArray());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put(
                "filters",
                Map.of(
                        "from",
                        from == null ? "" : from,
                        "to",
                        to == null ? "" : to,
                        "categoryId",
                        categoryId == null ? "" : categoryId));
        response.put("totals", totals);
        response.put("monthlyReceived", monthlyReceived);
        response.put("monthlyReturned", monthlyReturned);
        response.put("trend", mergeTrend(monthlyReceived, monthlyReturned));
        response.put("byCategory", byCategory);
        response.put("byAdmin", byAdmin);
        response.put("byStorage", byStorage);
        return response;
    }

    private List<Map<String, Object>> mergeTrend(
            List<Map<String, Object>> received, List<Map<String, Object>> returned) {
        Map<String, Map<String, Object>> merged = new java.util.TreeMap<>();
        for (Map<String, Object> row : received) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("month", row.get("month"));
            entry.put("received", row.get("count"));
            entry.put("returned", 0);
            merged.put(String.valueOf(row.get("month")), entry);
        }
        for (Map<String, Object> row : returned) {
            String month = String.valueOf(row.get("month"));
            Map<String, Object> entry =
                    merged.computeIfAbsent(
                            month,
                            key -> {
                                Map<String, Object> created = new LinkedHashMap<>();
                                created.put("month", key);
                                created.put("received", 0);
                                created.put("returned", 0);
                                return created;
                            });
            entry.put("returned", row.get("count"));
        }
        return new ArrayList<>(merged.values());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> reportItems(String from, String to, Long categoryId, boolean csv) {
        List<Object> args = new ArrayList<>();
        String where = filterSql(from, to, categoryId, args);
        List<Map<String, Object>> rows =
                jdbc.queryForList(
                        "SELECT i.item_code AS itemCode, i.item_name AS itemName, c.category_name"
                            + " AS categoryName, i.brand, i.colour, DATE_FORMAT(i.found_date,"
                            + " '%Y-%m-%d') AS foundDate, i.found_location AS foundLocation,"
                            + " i.status, i.received_at AS receivedAt, i.published_at AS"
                            + " publishedAt, i.returned_at AS returnedAt, u.full_name AS"
                            + " responsibleAdmin, l.location_code AS storageLocation FROM"
                            + " found_items i JOIN item_categories c ON c.id = i.category_id JOIN"
                            + " admin_users u ON u.id = i.responsible_admin_id JOIN"
                            + " storage_locations l ON l.id = i.storage_location_id"
                                + where
                                + " ORDER BY i.item_code",
                        args.toArray());
        Map<String, Object> response = new LinkedHashMap<>();
        if (csv) {
            List<String[]> data = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                data.add(
                        new String[] {
                            str(row.get("itemCode")),
                            str(row.get("itemName")),
                            str(row.get("categoryName")),
                            str(row.get("brand")),
                            str(row.get("colour")),
                            str(row.get("foundDate")),
                            str(row.get("foundLocation")),
                            str(row.get("status")),
                            str(row.get("receivedAt")),
                            str(row.get("publishedAt")),
                            str(row.get("returnedAt")),
                            str(row.get("responsibleAdmin")),
                            str(row.get("storageLocation"))
                        });
            }
            response.put("filename", "found-items-report.csv");
            response.put(
                    "csv",
                    toCsv(
                            new String[] {
                                "Item ID",
                                "Item Name",
                                "Category",
                                "Brand",
                                "Colour",
                                "Found Date",
                                "Found Location",
                                "Status",
                                "Received At",
                                "Published At",
                                "Returned At",
                                "Responsible Admin",
                                "Storage Location"
                            },
                            data));
        } else {
            response.put("items", rows);
        }
        return response;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> reportReturns(String from, String to, Long categoryId, boolean csv) {
        List<Object> args = new ArrayList<>();
        String where =
                filterSql(from, to, categoryId, args).replace("i.received_at", "r.handover_date");
        List<Map<String, Object>> rows =
                jdbc.queryForList(
                        "SELECT i.item_code AS itemCode, i.item_name AS itemName, c.category_name"
                            + " AS categoryName, r.receiving_person_name AS receivingPersonName,"
                            + " r.receiving_register_number AS receivingRegisterNumber,"
                            + " DATE_FORMAT(r.handover_date, '%Y-%m-%d') AS handoverDate,"
                            + " r.handover_time AS handoverTime, u.full_name AS handedOverBy,"
                            + " r.notes, r.created_at AS createdAt FROM return_records r JOIN"
                            + " found_items i ON i.id = r.item_id JOIN item_categories c ON c.id ="
                            + " i.category_id JOIN admin_users u ON u.id ="
                            + " r.handed_over_by_admin_id"
                                + where
                                + " ORDER BY r.handover_date DESC, r.id DESC",
                        args.toArray());
        Map<String, Object> response = new LinkedHashMap<>();
        if (csv) {
            List<String[]> data = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                data.add(
                        new String[] {
                            str(row.get("itemCode")),
                            str(row.get("itemName")),
                            str(row.get("categoryName")),
                            str(row.get("receivingPersonName")),
                            str(row.get("receivingRegisterNumber")),
                            str(row.get("handoverDate")),
                            str(row.get("handoverTime")),
                            str(row.get("handedOverBy")),
                            str(row.get("notes")),
                            str(row.get("createdAt"))
                        });
            }
            response.put("filename", "item-returns-report.csv");
            response.put(
                    "csv",
                    toCsv(
                            new String[] {
                                "Item ID",
                                "Item Name",
                                "Category",
                                "Receiving Person",
                                "Register Number",
                                "Handover Date",
                                "Handover Time",
                                "Handed Over By",
                                "Notes",
                                "Recorded At"
                            },
                            data));
        } else {
            response.put("items", rows);
        }
        return response;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> activityLogs(int page, int size, String actionType, String search) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (actionType != null && !actionType.isBlank()) {
            where.append(" AND a.action_type = ?");
            args.add(actionType.trim().toUpperCase());
        }
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim() + "%";
            where.append(
                    " AND (a.description LIKE ? OR a.entity_id LIKE ? OR COALESCE(u.full_name, '')"
                        + " LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
        }
        Long total =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM activity_logs a "
                                + "LEFT JOIN admin_users u ON u.id = a.admin_user_id"
                                + where,
                        Long.class,
                        args.toArray());
        List<Object> paged = new ArrayList<>(args);
        paged.add(size);
        paged.add((page - 1) * size);
        List<AdminViews.ActivityView> rows =
                jdbc.query(
                        "SELECT a.id, a.admin_user_id, COALESCE(u.full_name, 'Public submission')"
                            + " AS admin_name, a.action_type, a.entity_type, a.entity_id,"
                            + " a.description, a.timestamp FROM activity_logs a LEFT JOIN"
                            + " admin_users u ON u.id = a.admin_user_id"
                                + where
                                + " ORDER BY a.timestamp DESC, a.id DESC LIMIT ? OFFSET ?",
                        new BeanPropertyRowMapper<>(AdminViews.ActivityView.class),
                        paged.toArray());
        AdminViews.PageResult<AdminViews.ActivityView> result =
                SubmissionService.page(rows, page, size, total);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("items", result.getItems());
        response.put(
                "actionTypes",
                jdbc.queryForList(
                        "SELECT DISTINCT action_type FROM activity_logs ORDER BY 1", String.class));
        response.put("page", result.getPage());
        response.put("pageSize", result.getPageSize());
        response.put("total", result.getTotal());
        response.put("totalPages", result.getTotalPages());
        return response;
    }

    private long scalar(String sql, List<Object> args) {
        Long value = jdbc.queryForObject(sql, Long.class, args.toArray());
        return value == null ? 0 : value;
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }

    /** Null-safe conversion of a JDBC column value for CSV export. */
    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String toCsv(String[] headers, List<String[]> rows) {
        StringBuilder builder = new StringBuilder(String.join(",", headers)).append("\n");
        for (String[] row : rows) {
            for (int i = 0; i < row.length; i++) {
                if (i > 0) {
                    builder.append(',');
                }
                String value = row[i] == null ? "" : row[i];
                // Keep exported cells as data, including user-supplied text beginning with formula
                // markers.
                String leading = value.stripLeading();
                if (!leading.isEmpty() && "=+-@".indexOf(leading.charAt(0)) >= 0)
                    value = "'" + value;
                builder.append('"').append(value.replace("\"", "\"\"")).append('"');
            }
            builder.append('\n');
        }
        return builder.toString();
    }
}
