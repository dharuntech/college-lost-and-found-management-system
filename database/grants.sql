-- Run as a DBA on a dedicated application account. Replace '%' with 'localhost' for a local-only user.
-- The official Docker MySQL image initially grants all schema rights. Narrow that grant here.
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'campus_app'@'%';
GRANT SELECT ON campus_lost_found.* TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.admin_users TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.admin_profiles TO 'campus_app'@'%';
GRANT INSERT, DELETE ON campus_lost_found.admin_sessions TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.student_users TO 'campus_app'@'%';
GRANT INSERT, DELETE ON campus_lost_found.student_sessions TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.lost_item_reports TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.lost_report_matches TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.student_notifications TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.found_item_submissions TO 'campus_app'@'%';
GRANT INSERT ON campus_lost_found.found_items TO 'campus_app'@'%';
GRANT UPDATE (item_name,category_id,brand,colour,public_description,private_description,found_location,found_date,
              responsible_admin_id,storage_location_id,status,published_at,returned_at,is_demo,updated_at)
    ON campus_lost_found.found_items TO 'campus_app'@'%';
GRANT INSERT, UPDATE, DELETE ON campus_lost_found.item_images TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.storage_locations TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.item_categories TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.app_settings TO 'campus_app'@'%';
GRANT INSERT, UPDATE ON campus_lost_found.id_counters TO 'campus_app'@'%';
GRANT INSERT ON campus_lost_found.custody_logs TO 'campus_app'@'%';
GRANT INSERT ON campus_lost_found.return_records TO 'campus_app'@'%';
GRANT INSERT ON campus_lost_found.activity_logs TO 'campus_app'@'%';
