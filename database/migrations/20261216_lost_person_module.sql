-- Non-destructive additive migration for the CampusFind Lost Person & Notification Module.
-- Safe to run on an existing campus_lost_found database with live records.

SET NAMES utf8mb4;
USE campus_lost_found;

CREATE TABLE IF NOT EXISTS lost_item_reports (
  id                          BIGINT       NOT NULL AUTO_INCREMENT,
  report_reference            VARCHAR(40)  NOT NULL,
  student_user_id             BIGINT       NOT NULL,
  item_name                   VARCHAR(180) NOT NULL,
  category_id                 BIGINT       NOT NULL,
  brand                       VARCHAR(120) NOT NULL DEFAULT '',
  colour                      VARCHAR(80)  NOT NULL DEFAULT '',
  description                 TEXT         NOT NULL,
  private_identifying_details TEXT         NULL,
  lost_location               VARCHAR(255) NOT NULL,
  lost_date                   DATE         NOT NULL,
  lost_time                   VARCHAR(8)   NOT NULL DEFAULT '',
  photo_path                  VARCHAR(255) NOT NULL DEFAULT '',
  status                      VARCHAR(30)  NOT NULL DEFAULT 'OPEN',
  matched_submission_id       BIGINT       NULL,
  matched_item_id             BIGINT       NULL,
  created_at                  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at                  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_lost_reports_reference (report_reference),
  CONSTRAINT chk_lost_report_status CHECK (status IN ('OPEN','MATCH_REPORTED','READY_FOR_COLLECTION','RETURNED','CLOSED')),
  KEY ix_lost_reports_status (status, created_at),
  KEY ix_lost_reports_student (student_user_id, created_at),
  KEY ix_lost_reports_category (category_id),
  CONSTRAINT fk_lost_reports_student FOREIGN KEY (student_user_id) REFERENCES student_users (id),
  CONSTRAINT fk_lost_reports_category FOREIGN KEY (category_id) REFERENCES item_categories (id),
  CONSTRAINT fk_lost_reports_submission FOREIGN KEY (matched_submission_id) REFERENCES found_item_submissions (id),
  CONSTRAINT fk_lost_reports_item FOREIGN KEY (matched_item_id) REFERENCES found_items (id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS lost_report_matches (
  id                BIGINT      NOT NULL AUTO_INCREMENT,
  lost_report_id    BIGINT      NOT NULL,
  submission_id     BIGINT      NOT NULL,
  finder_student_id BIGINT      NULL,
  selected_admin_id BIGINT      NOT NULL,
  found_item_id     BIGINT      NULL,
  match_status      VARCHAR(30) NOT NULL DEFAULT 'PENDING_RECEIPT',
  admin_notes       TEXT        NULL,
  created_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_lost_match_submission (submission_id),
  CONSTRAINT chk_lost_match_status CHECK (match_status IN ('PENDING_RECEIPT','CONFIRMED','REJECTED','RETURNED')),
  KEY ix_lost_matches_report (lost_report_id, created_at),
  CONSTRAINT fk_lost_matches_report FOREIGN KEY (lost_report_id) REFERENCES lost_item_reports (id),
  CONSTRAINT fk_lost_matches_submission FOREIGN KEY (submission_id) REFERENCES found_item_submissions (id),
  CONSTRAINT fk_lost_matches_finder FOREIGN KEY (finder_student_id) REFERENCES student_users (id),
  CONSTRAINT fk_lost_matches_admin FOREIGN KEY (selected_admin_id) REFERENCES admin_users (id),
  CONSTRAINT fk_lost_matches_item FOREIGN KEY (found_item_id) REFERENCES found_items (id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS student_notifications (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  student_user_id   BIGINT       NOT NULL,
  lost_report_id    BIGINT       NULL,
  match_id          BIGINT       NULL,
  notification_type VARCHAR(40)  NOT NULL,
  title             VARCHAR(180) NOT NULL,
  message           TEXT         NOT NULL,
  report_reference  VARCHAR(40)  NOT NULL DEFAULT '',
  item_name         VARCHAR(180) NOT NULL DEFAULT '',
  admin_name        VARCHAR(150) NOT NULL DEFAULT '',
  item_code         VARCHAR(30)  NOT NULL DEFAULT '',
  match_status      VARCHAR(30)  NOT NULL DEFAULT '',
  is_read           TINYINT(1)   NOT NULL DEFAULT 0,
  read_at           DATETIME(6)  NULL,
  created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_notifications_student_read (student_user_id, is_read, created_at),
  CONSTRAINT fk_notifications_student FOREIGN KEY (student_user_id) REFERENCES student_users (id),
  CONSTRAINT fk_notifications_report FOREIGN KEY (lost_report_id) REFERENCES lost_item_reports (id),
  CONSTRAINT fk_notifications_match FOREIGN KEY (match_id) REFERENCES lost_report_matches (id)
) ENGINE = InnoDB;

SET @col_lr := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'campus_lost_found'
    AND TABLE_NAME = 'found_item_submissions'
    AND COLUMN_NAME = 'lost_report_id'
);
SET @stmt_lr := IF(@col_lr = 0,
  'ALTER TABLE found_item_submissions ADD COLUMN lost_report_id BIGINT NULL AFTER student_user_id, ADD KEY ix_submissions_lost_report (lost_report_id), ADD CONSTRAINT fk_submissions_lost_report FOREIGN KEY (lost_report_id) REFERENCES lost_item_reports (id)',
  'SELECT 1'
);
PREPARE s_lr FROM @stmt_lr;
EXECUTE s_lr;
DEALLOCATE PREPARE s_lr;

GRANT INSERT, UPDATE ON campus_lost_found.lost_item_reports TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.lost_report_matches TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.student_notifications TO 'campus_app'@'%';
FLUSH PRIVILEGES;
