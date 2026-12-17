-- ===========================================================================
-- Campus Lost & Found Management System — MySQL 8 schema
-- Run with:  mysql -u root -p < database/schema.sql
-- ===========================================================================
CREATE DATABASE IF NOT EXISTS campus_lost_found
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campus_lost_found;

-- Fresh installation schema. Does not drop or clear any existing data.
SET NAMES utf8mb4;

-- ------------------------------------------------------------------ admins
CREATE TABLE IF NOT EXISTS admin_users (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  full_name     VARCHAR(150) NOT NULL,
  email         VARCHAR(190) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role          VARCHAR(30)  NOT NULL DEFAULT 'ADMIN',
  active        TINYINT(1)   NOT NULL DEFAULT 1,
  created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  CONSTRAINT chk_user_role CHECK (role IN ('ADMIN','SUPER_ADMIN','FACULTY')),
  UNIQUE KEY uk_admin_users_email (email)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS admin_profiles (
  id                     BIGINT       NOT NULL AUTO_INCREMENT,
  admin_user_id          BIGINT       NOT NULL,
  department             VARCHAR(120) NOT NULL DEFAULT '',
  designation            VARCHAR(120) NOT NULL DEFAULT '',
  phone_number           VARCHAR(40)  NOT NULL DEFAULT '',
  official_email         VARCHAR(190) NOT NULL DEFAULT '',
  building               VARCHAR(120) NOT NULL DEFAULT '',
  floor                  VARCHAR(60)  NOT NULL DEFAULT '',
  cabin_number           VARCHAR(60)  NOT NULL DEFAULT '',
  office_hours           VARCHAR(120) NOT NULL DEFAULT '',
  public_contact_enabled TINYINT(1)   NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_admin_profiles_user (admin_user_id),
  KEY ix_admin_profiles_department (department),
  CONSTRAINT fk_admin_profiles_user FOREIGN KEY (admin_user_id) REFERENCES admin_users (id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS admin_sessions (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  token_hash    VARCHAR(128) NOT NULL,
  admin_user_id BIGINT       NOT NULL,
  expires_at    DATETIME(6)  NOT NULL,
  created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_admin_sessions_token (token_hash),
  KEY ix_admin_sessions_expiry (expires_at),
  KEY ix_admin_sessions_user (admin_user_id),
  CONSTRAINT fk_admin_sessions_user FOREIGN KEY (admin_user_id) REFERENCES admin_users (id)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------- students
CREATE TABLE IF NOT EXISTS student_users (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  student_reference VARCHAR(40)  NOT NULL,
  full_name         VARCHAR(150) NOT NULL,
  email             VARCHAR(190) NOT NULL,
  department        VARCHAR(120) NOT NULL DEFAULT '',
  register_number   VARCHAR(60)  NOT NULL DEFAULT '',
  account_status    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  email_verified    TINYINT(1)   NOT NULL DEFAULT 0,
  created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  last_login_at     DATETIME(6)  NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_student_users_reference (student_reference),
  UNIQUE KEY uk_student_users_email (email),
  CONSTRAINT chk_student_status CHECK (account_status IN ('ACTIVE','INACTIVE','SUSPENDED'))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS student_sessions (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  token_hash      VARCHAR(128) NOT NULL,
  student_user_id BIGINT       NOT NULL,
  expires_at      DATETIME(6)  NOT NULL,
  created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_student_sessions_token (token_hash),
  KEY ix_student_sessions_expiry (expires_at),
  KEY ix_student_sessions_user (student_user_id),
  CONSTRAINT fk_student_sessions_user FOREIGN KEY (student_user_id) REFERENCES student_users (id)
) ENGINE = InnoDB;

-- -------------------------------------------------------------- categories
CREATE TABLE IF NOT EXISTS item_categories (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  category_name VARCHAR(120) NOT NULL,
  description   TEXT         NULL,
  active        TINYINT(1)   NOT NULL DEFAULT 1,
  created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_item_categories_name (category_name)
) ENGINE = InnoDB;

-- -------------------------------------------------------- storage locations
CREATE TABLE IF NOT EXISTS storage_locations (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  location_code VARCHAR(60)  NOT NULL,
  building      VARCHAR(120) NOT NULL,
  floor         VARCHAR(60)  NOT NULL DEFAULT '',
  room          VARCHAR(120) NOT NULL DEFAULT '',
  cabinet       VARCHAR(60)  NOT NULL DEFAULT '',
  shelf         VARCHAR(60)  NOT NULL DEFAULT '',
  locker        VARCHAR(60)  NOT NULL DEFAULT '',
  box           VARCHAR(60)  NOT NULL DEFAULT '',
  description   TEXT         NULL,
  active        TINYINT(1)   NOT NULL DEFAULT 1,
  created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_storage_locations_code (location_code)
) ENGINE = InnoDB;

-- ------------------------------------------------------------- submissions
CREATE TABLE IF NOT EXISTS found_item_submissions (
  id                      BIGINT       NOT NULL AUTO_INCREMENT,
  submission_reference    VARCHAR(40)  NOT NULL,
  submission_fingerprint  VARCHAR(64)  NULL,
  finder_name             VARCHAR(150) NOT NULL,
  finder_register_number  VARCHAR(60)  NOT NULL DEFAULT '',
  finder_department       VARCHAR(120) NOT NULL DEFAULT '',
  finder_phone            VARCHAR(40)  NOT NULL DEFAULT '',
  item_name               VARCHAR(180) NOT NULL,
  category_id             BIGINT       NOT NULL,
  brand                   VARCHAR(120) NOT NULL DEFAULT '',
  colour                  VARCHAR(80)  NOT NULL DEFAULT '',
  description             TEXT         NOT NULL,
  identifying_details     TEXT         NULL,
  found_location          VARCHAR(255) NOT NULL,
  found_date              DATE         NOT NULL,
  found_time              VARCHAR(8)   NOT NULL DEFAULT '',
  selected_admin_id       BIGINT       NOT NULL,
  student_user_id         BIGINT       NULL,
  lost_report_id          BIGINT       NULL,
  submission_status       VARCHAR(20)  NOT NULL DEFAULT 'SUBMITTED',
  internal_notes          TEXT         NULL,
  rejection_reason        TEXT         NULL,
  received_confirmation_at DATETIME(6) NULL,
  submitted_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_submissions_reference (submission_reference),
  UNIQUE KEY uk_submission_fingerprint (submission_fingerprint),
  CONSTRAINT chk_submission_status CHECK (submission_status IN ('SUBMITTED','CONFIRMED','REJECTED')),
  KEY ix_submissions_status (submission_status, submitted_at),
  KEY ix_submissions_admin (selected_admin_id),
  KEY ix_submissions_student (student_user_id),
  KEY ix_submissions_date (submitted_at),
  CONSTRAINT fk_submissions_category FOREIGN KEY (category_id) REFERENCES item_categories (id),
  CONSTRAINT fk_submissions_admin FOREIGN KEY (selected_admin_id) REFERENCES admin_users (id),
  CONSTRAINT fk_submissions_student FOREIGN KEY (student_user_id) REFERENCES student_users (id)
) ENGINE = InnoDB;

-- ------------------------------------------------------------ found items
CREATE TABLE IF NOT EXISTS found_items (
  id                   BIGINT       NOT NULL AUTO_INCREMENT,
  item_code            VARCHAR(30)  NOT NULL,
  source_submission_id BIGINT       NULL,
  item_name            VARCHAR(180) NOT NULL,
  category_id          BIGINT       NOT NULL,
  brand                VARCHAR(120) NOT NULL DEFAULT '',
  colour               VARCHAR(80)  NOT NULL DEFAULT '',
  public_description   TEXT         NULL,
  private_description  TEXT         NULL,
  found_location       VARCHAR(255) NOT NULL,
  found_date           DATE         NOT NULL,
  received_by_admin_id BIGINT       NOT NULL,
  responsible_admin_id BIGINT       NOT NULL,
  storage_location_id  BIGINT       NOT NULL,
  status               VARCHAR(20)  NOT NULL DEFAULT 'RECEIVED',
  received_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  published_at         DATETIME(6)  NULL,
  returned_at          DATETIME(6)  NULL,
  is_demo              TINYINT(1)   NOT NULL DEFAULT 0,
  demo_key             VARCHAR(64)  NULL,
  created_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_found_items_code (item_code),
  UNIQUE KEY uk_found_items_demo_key (demo_key),
  UNIQUE KEY uk_items_source (source_submission_id),
  CONSTRAINT chk_item_state CHECK (status IN ('RECEIVED','AVAILABLE','RETURNED','ARCHIVED')),
  CONSTRAINT chk_return_state CHECK ((status='RETURNED') = (returned_at IS NOT NULL)),
  CONSTRAINT chk_public_state CHECK (status <> 'AVAILABLE' OR published_at IS NOT NULL),
  KEY ix_items_status (status, published_at),
  KEY ix_items_search (status,category_id,found_date),
  KEY ix_items_location (found_location),
  KEY ix_items_receipt (received_at),
  KEY ix_items_responsible (responsible_admin_id, status),
  KEY ix_items_category (category_id),
  KEY ix_items_admin (received_by_admin_id),
  KEY ix_items_storage (storage_location_id),
  KEY ix_items_found_date (found_date),
  KEY ix_items_name (item_name),
  CONSTRAINT fk_items_submission FOREIGN KEY (source_submission_id) REFERENCES found_item_submissions (id),
  CONSTRAINT fk_items_category FOREIGN KEY (category_id) REFERENCES item_categories (id),
  CONSTRAINT fk_items_admin FOREIGN KEY (received_by_admin_id) REFERENCES admin_users (id),
  CONSTRAINT fk_items_responsible FOREIGN KEY (responsible_admin_id) REFERENCES admin_users(id),
  CONSTRAINT fk_items_storage FOREIGN KEY (storage_location_id) REFERENCES storage_locations (id)
) ENGINE = InnoDB;

-- --------------------------------------------------------------- item images
CREATE TABLE IF NOT EXISTS item_images (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  item_id           BIGINT       NULL,
  submission_id     BIGINT       NULL,
  file_path         VARCHAR(255) NOT NULL,
  original_filename VARCHAR(255) NOT NULL DEFAULT '',
  mime_type         VARCHAR(100) NOT NULL,
  file_size         INT          NOT NULL DEFAULT 0,
  uploaded_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_images_path (file_path),
  CONSTRAINT chk_images_parent CHECK (item_id IS NOT NULL OR submission_id IS NOT NULL),
  KEY ix_images_item (item_id),
  KEY ix_images_submission (submission_id),
  CONSTRAINT fk_images_item FOREIGN KEY (item_id) REFERENCES found_items (id),
  CONSTRAINT fk_images_submission FOREIGN KEY (submission_id) REFERENCES found_item_submissions (id)
) ENGINE = InnoDB;

-- --------------------------------------------------------------- custody logs
CREATE TABLE IF NOT EXISTS custody_logs (
  id                     BIGINT       NOT NULL AUTO_INCREMENT,
  item_id                BIGINT       NOT NULL,
  action_type            VARCHAR(40)  NOT NULL,
  performed_by_admin_id  BIGINT       NOT NULL,
  previous_location_id   BIGINT       NULL,
  new_location_id        BIGINT       NULL,
  description            TEXT         NULL,
  event_timestamp        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_custody_item (item_id),
  CONSTRAINT fk_custody_item FOREIGN KEY (item_id) REFERENCES found_items (id),
  CONSTRAINT fk_custody_admin FOREIGN KEY (performed_by_admin_id) REFERENCES admin_users (id),
  CONSTRAINT fk_custody_prev FOREIGN KEY (previous_location_id) REFERENCES storage_locations (id),
  CONSTRAINT fk_custody_new FOREIGN KEY (new_location_id) REFERENCES storage_locations (id)
) ENGINE = InnoDB;

-- -------------------------------------------------------------- return records
CREATE TABLE IF NOT EXISTS return_records (
  id                       BIGINT       NOT NULL AUTO_INCREMENT,
  item_id                  BIGINT       NOT NULL,
  receiving_person_name    VARCHAR(180) NOT NULL,
  receiving_register_number VARCHAR(60) NOT NULL DEFAULT '',
  receiving_department     VARCHAR(120) NOT NULL DEFAULT '',
  receiving_phone          VARCHAR(40)  NOT NULL DEFAULT '',
  id_card_photo_path       VARCHAR(255) NOT NULL DEFAULT '',
  qr_code_data             VARCHAR(255) NOT NULL DEFAULT '',
  id_card_verified         TINYINT(1)   NOT NULL DEFAULT 0,
  handed_over_by_admin_id  BIGINT       NOT NULL,
  handover_date            DATE         NOT NULL,
  handover_time            VARCHAR(8)   NOT NULL DEFAULT '',
  notes                    TEXT         NULL,
  created_at               DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_returns_item (item_id),
  KEY ix_returns_date (handover_date),
  CONSTRAINT fk_returns_item FOREIGN KEY (item_id) REFERENCES found_items (id),
  CONSTRAINT fk_returns_admin FOREIGN KEY (handed_over_by_admin_id) REFERENCES admin_users (id)
) ENGINE = InnoDB;

-- -------------------------------------------------------------- activity logs
CREATE TABLE IF NOT EXISTS activity_logs (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  admin_user_id BIGINT      NULL,
  action_type   VARCHAR(60) NOT NULL,
  entity_type   VARCHAR(60) NOT NULL,
  entity_id     VARCHAR(60) NOT NULL DEFAULT '',
  description   TEXT        NULL,
  timestamp     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_activity_entity (entity_type, entity_id, timestamp),
  KEY ix_activity_time (timestamp),
  KEY ix_activity_action (action_type),
  CONSTRAINT fk_activity_admin FOREIGN KEY (admin_user_id) REFERENCES admin_users (id)
) ENGINE = InnoDB;

-- ------------------------------------------- supporting runtime tables
-- NOTE: `last_value` is a reserved word in MySQL 8 (window functions) and is
-- therefore always quoted. The counter row is updated with a single atomic
-- upsert inside the caller's transaction, which keeps identifiers unique under
-- concurrent requests and avoids gaps on rollback.
CREATE TABLE IF NOT EXISTS id_counters (
  name         VARCHAR(60) NOT NULL,
  `last_value` INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (name)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS app_settings (
  setting_key   VARCHAR(80) NOT NULL,
  setting_value TEXT        NULL,
  updated_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (setting_key)
) ENGINE = InnoDB;

-- -------------------------------------------------------- lost item reports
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
