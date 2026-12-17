package com.college.lostfound.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Concurrency-safe, permanent, human-readable identifier generator.
 *
 * <p>The counter row is updated with a single atomic upsert; because callers run inside the same
 * database transaction as the insert, the row stays locked until commit. This prevents duplicate
 * identifiers under concurrent requests and prevents gaps when a transaction is rolled back.
 */
@Service
@org.springframework.transaction.annotation.Transactional(
        propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
public class ItemCodeService {

    private final JdbcTemplate jdbc;

    public ItemCodeService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private String nextCode(String counterName, String prefix, int width) {
        jdbc.update(
                "INSERT INTO id_counters (name, `last_value`) VALUES (?, 1) "
                        + "ON DUPLICATE KEY UPDATE `last_value` = `last_value` + 1",
                counterName);
        Integer value =
                jdbc.queryForObject(
                        "SELECT `last_value` FROM id_counters WHERE name = ?",
                        Integer.class,
                        counterName);
        int current = value == null ? 1 : value;
        return prefix + String.format(java.util.Locale.ROOT, "%0" + width + "d", current);
    }

    public String nextItemCode() {
        return nextCode("item_code", "ITEM-", 6);
    }

    public String nextSubmissionReference() {
        return nextCode("submission_ref", "SUB-", 6);
    }

    public String nextLocationCode() {
        return nextCode("location_code", "LOC-", 3);
    }

    public String nextStudentReference() {
        return nextCode("student_ref", "STU-", 6);
    }

    public String nextLostReportReference() {
        return nextCode("lost_report_ref", "LOST-", 6);
    }
}
