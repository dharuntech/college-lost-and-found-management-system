-- ===========================================================================
-- Campus Lost & Found — fictional demonstration data
-- Every name, number and e-mail address below is fictional (.example domains
-- and placeholder phone numbers). Replace them before any real deployment.
-- First boot requires SEED_ADMIN_EMAIL and SEED_ADMIN_PASSWORD. The account below cannot sign in until then.
-- ===========================================================================
USE campus_lost_found;
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO admin_users (id, full_name, email, password_hash, role, active) VALUES
 (1, 'Demo Administrator', 'admin@campus-lostfound.example', '!initialize', 'ADMIN', 1),
 (2, 'Prof. Demo R. Iyer', 'iyer.demo@campus-lostfound.example', CONCAT('!', UUID()), 'FACULTY', 1),
 (3, 'Dr. Demo M. Fernandes', 'fernandes.demo@campus-lostfound.example', CONCAT('!', UUID()), 'FACULTY', 1),
 (4, 'Mr. Demo S. Kulkarni', 'kulkarni.demo@campus-lostfound.example', CONCAT('!', UUID()), 'FACULTY', 1),
 (5, 'Ms. Demo P. Nair', 'nair.demo@campus-lostfound.example', CONCAT('!', UUID()), 'FACULTY', 1);

INSERT INTO admin_profiles (admin_user_id, department, designation, phone_number, official_email, building, floor, cabin_number, office_hours) VALUES
 (1, 'Administration', 'Campus Lost & Found Administrator', '+91-00000-00001', 'office@campus-lostfound.example', 'Main Block', 'Ground Floor', 'Administrative Office', 'Mon-Sat, 9:30 AM - 5:30 PM'),
 (2, 'Computer Science & Engineering', 'Associate Professor', '+91-00000-00002', 'iyer.demo@campus-lostfound.example', 'Academic Block A', 'First Floor', 'A-104', 'Mon-Fri, 10:00 AM - 4:00 PM'),
 (3, 'Central Library', 'Librarian', '+91-00000-00003', 'fernandes.demo@campus-lostfound.example', 'Library Block', 'Ground Floor', 'L-012 (Circulation Desk)', 'Mon-Sat, 8:30 AM - 6:00 PM'),
 (4, 'Student Welfare Office', 'Assistant Registrar', '+91-00000-00004', 'kulkarni.demo@campus-lostfound.example', 'Admin Block', 'Ground Floor', 'A-003', 'Mon-Fri, 10:00 AM - 5:00 PM'),
 (5, 'Electronics & Communication', 'Assistant Professor', '+91-00000-00005', 'nair.demo@campus-lostfound.example', 'Academic Block B', 'Second Floor', 'B-207', 'Tue-Sat, 11:00 AM - 4:00 PM');

INSERT INTO item_categories (id, category_name, description, active) VALUES
 (1, 'Electronics', 'Phones, chargers, earphones, calculators and other electronic devices.', 1),
 (2, 'Watches', 'Wrist watches and smart watches.', 1),
 (3, 'Mobile Accessories', 'Covers, power banks, cables and screen protectors.', 1),
 (4, 'Bags', 'Backpacks, laptop bags, handbags and totes.', 1),
 (5, 'Books', 'Textbooks, notebooks and reference material.', 1),
 (6, 'Stationery', 'Pens, geometry boxes, files and organisers.', 1),
 (7, 'ID Cards', 'College identity cards, library cards and access cards.', 1),
 (8, 'Documents', 'Files, certificates, mark sheets and printouts.', 1),
 (9, 'Clothing', 'Jackets, caps, scarves and other wearable items.', 1),
 (10, 'Keys', 'Room keys, bike keys and key bunches.', 1),
 (11, 'Accessories', 'Umbrellas, water bottles, belts, spectacles and similar items.', 1),
 (12, 'Other', 'Items that do not fit into any other category.', 1);

INSERT INTO storage_locations (id, location_code, building, floor, room, cabinet, shelf, locker, box, description, active) VALUES
 (1, 'LOC-001', 'Main Block', 'Ground Floor', 'Administrative Office', 'C-02', 'S-03', '', 'B-04', 'Lost & Found counter storage cabinet.', 1),
 (2, 'LOC-002', 'Library Block', 'Ground Floor', 'Circulation Desk Store', 'L-01', 'S-01', '', '', 'Library custody shelf behind the circulation desk.', 1),
 (3, 'LOC-003', 'Academic Block B', 'Second Floor', 'Department of Electronics', 'C-04', 'S-02', 'LK-07', '', 'Department custody locker.', 1),
 (4, 'LOC-004', 'Admin Block', 'Ground Floor', 'Student Welfare Office', 'C-11', 'S-05', '', 'B-01', 'Student Welfare lost property box.', 1),
 (5, 'LOC-005', 'Main Block', 'Basement', 'Old Records Room', '', '', 'LK-01', '', 'Archived items awaiting disposal review. Not for new assignments.', 0);

INSERT INTO found_item_submissions
 (id, submission_reference, finder_name, finder_register_number, finder_department, finder_phone,
  item_name, category_id, brand, colour, description, found_location, found_date, found_time,
  selected_admin_id, submission_status, internal_notes, rejection_reason, received_confirmation_at, submitted_at) VALUES
 (1, 'SUB-000001', 'Demo Student One', 'DEMO-REG-1001', 'Computer Science & Engineering', '+91-00000-10001',
  'Black Folding Umbrella', 11, 'DemoBrand', 'Black',
  'Black three-fold umbrella with a curved wooden handle and a small tear on the second panel. The strap is still attached.',
  'Main Canteen, near the west entrance', DATE_SUB(CURDATE(), INTERVAL 2 DAY), '13:20',
  2, 'SUBMITTED', '', '', NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)),
 (2, 'SUB-000002', 'Demo Student Two', 'DEMO-REG-1002', 'Electronics & Communication', '+91-00000-10002',
  'Canvas Tote Bag', 4, '', 'Yellow',
  'Mustard yellow canvas tote with two long shoulder straps.',
  'Lecture Hall Complex, Room LH-204', DATE_SUB(CURDATE(), INTERVAL 1 DAY), '16:05',
  4, 'SUBMITTED', '', '', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (3, 'SUB-000003', 'Demo Student Three', 'DEMO-REG-1003', 'Mechanical Engineering', '+91-00000-10003',
  'Scientific Calculator', 1, 'DemoCalc', 'Grey',
  'Grey scientific calculator with a slide-on cover; the name sticker on the back has faded. Submitted to the Central Library desk.',
  'Central Library, second floor reading room', DATE_SUB(CURDATE(), INTERVAL 1 DAY), '10:15',
  3, 'SUBMITTED', '', '', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (4, 'SUB-000004', 'Demo Student Four', 'DEMO-REG-1004', 'Civil Engineering', '+91-00000-10004',
  'Silver Wristwatch', 2, 'DemoTime', 'Silver',
  'Silver analogue wristwatch with a stainless steel strap and a slightly scratched mineral glass.',
  'Sports Ground, near the north goal post', DATE_SUB(CURDATE(), INTERVAL 3 DAY), '17:30',
  2, 'CONFIRMED', 'Physical item verified at the counter.', '', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
 (5, 'SUB-000005', 'Demo Student Five', 'DEMO-REG-1005', 'Computer Science & Engineering', '+91-00000-10005',
  'Canvas Tote Bag (duplicate entry)', 4, '', 'Yellow',
  'Reported the same tote that was already submitted. Duplicate entry created during a test of the submission form.',
  'Lecture Hall Complex, Room LH-204', DATE_SUB(CURDATE(), INTERVAL 1 DAY), '16:10',
  4, 'REJECTED', '', 'Duplicate of submission SUB-000002; the physical item is already in custody.', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (6, 'SUB-000006', 'Demo Student Six', 'DEMO-REG-1006', 'Information Technology', '+91-00000-10006',
  'Student Identity Card (Demo)', 7, '', 'White',
  'College identity card with a blue lanyard, belonging to a demo student of the Information Technology department.',
  'Bus Bay Number 2, near the main gate', DATE_SUB(CURDATE(), INTERVAL 9 DAY), '08:45',
  4, 'CONFIRMED', 'Card details match the demo student register.', '', DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY));

INSERT INTO found_items
 (id, item_code, source_submission_id, item_name, category_id, brand, colour, public_description, private_description,
  found_location, found_date, received_by_admin_id, responsible_admin_id, storage_location_id, status, received_at, published_at, returned_at, created_at) VALUES
 (1, 'ITEM-000001', 4, 'Silver Wristwatch', 2, 'DemoTime', 'Silver', 'An analog watch with a silver dial and stainless steel link strap.', 'Small engraving under the case.', 'Sports Ground',
  DATE_SUB(CURDATE(), INTERVAL 3 DAY), 2, 2, 2, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)),
 (2, 'ITEM-000002', 6, 'Campus ID Card', 7, '', 'Blue and white', 'A student ID card on a blue lanyard with a clear holder.', 'Student details withheld from the listing.', 'Main Gate Bus Bay',
  DATE_SUB(CURDATE(), INTERVAL 9 DAY), 4, 4, 1, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY), NULL, DATE_SUB(NOW(), INTERVAL 8 DAY)),
 (3, 'ITEM-000003', NULL, 'Navy Water Bottle', 11, '', 'Navy blue', 'An insulated steel bottle with a black screw cap and silver rim.', 'Faint mark on the base.', 'Central Library',
  DATE_SUB(CURDATE(), INTERVAL 14 DAY), 3, 3, 2, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 13 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY), NULL, DATE_SUB(NOW(), INTERVAL 13 DAY)),
 (4, 'ITEM-000004', NULL, 'Scientific Calculator', 1, '', 'Gray', 'A gray scientific calculator with a slide cover.', 'Demo return record.', 'Library Reading Room',
  DATE_SUB(CURDATE(), INTERVAL 35 DAY), 3, 3, 2, 'RETURNED', DATE_SUB(NOW(), INTERVAL 34 DAY), DATE_SUB(NOW(), INTERVAL 33 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 34 DAY)),
 (5, 'ITEM-000005', NULL, 'Burgundy Hoodie', 9, '', 'Burgundy', 'A plain burgundy sweatshirt with a hood.', 'Archived demo record.', 'Lecture Hall Complex',
  DATE_SUB(CURDATE(), INTERVAL 70 DAY), 4, 4, 3, 'ARCHIVED', DATE_SUB(NOW(), INTERVAL 68 DAY), NULL, NULL, DATE_SUB(NOW(), INTERVAL 68 DAY)),
 (6, 'ITEM-000006', NULL, 'Reading Glasses', 11, '', 'Silver', 'Folded wire-frame glasses with round lenses.', 'Not yet listed.', 'Student Center',
  DATE_SUB(CURDATE(), INTERVAL 2 DAY), 2, 2, 4, 'RECEIVED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (7, 'ITEM-000007', NULL, 'Keys with Blue Tag', 10, '', 'Blue', 'Three keys on a steel ring with a blue plastic key tag.', 'Check tag number in person.', 'Bicycle Parking',
  DATE_SUB(CURDATE(), INTERVAL 6 DAY), 5, 5, 1, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY), NULL, DATE_SUB(NOW(), INTERVAL 5 DAY)),
 (8, 'ITEM-000008', NULL, 'Brown Leather Wallet', 11, '', 'Brown', 'Folded brown leather wallet with stitched edges and a plain cover.', 'Contents recorded separately.', 'Engineering Block',
  DATE_SUB(CURDATE(), INTERVAL 4 DAY), 2, 2, 3, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), NULL, DATE_SUB(NOW(), INTERVAL 3 DAY)),
 (9, 'ITEM-000009', NULL, 'Green Notebook', 5, '', 'Forest green', 'A hardcover notebook with a black elastic band.', 'Inside cover marked with initials.', 'Science Building',
  DATE_SUB(CURDATE(), INTERVAL 11 DAY), 5, 5, 3, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY), NULL, DATE_SUB(NOW(), INTERVAL 10 DAY)),
 (10, 'ITEM-000010', NULL, 'Black Headphones', 1, '', 'Black', 'Wireless over-ear headphones with padded ear cups.', 'No charging cable.', 'Computer Lab',
  DATE_SUB(CURDATE(), INTERVAL 8 DAY), 2, 2, 3, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY), NULL, DATE_SUB(NOW(), INTERVAL 7 DAY)),
 (11, 'ITEM-000011', NULL, 'Keys with Leather Fob', 10, '', 'Brown and gold', 'Two brass keys on a ring with a dark leather fob.', 'Found by the door.', 'Auditorium',
  DATE_SUB(CURDATE(), INTERVAL 7 DAY), 4, 4, 4, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), NULL, DATE_SUB(NOW(), INTERVAL 6 DAY)),
 (12, 'ITEM-000012', NULL, 'Wireless Earbuds', 1, '', 'White', 'White in-ear earbuds in an open white charging case.', 'Charging port on bottom.', 'Main Cafeteria',
  DATE_SUB(CURDATE(), INTERVAL 2 DAY), 4, 4, 4, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (13, 'ITEM-000013', NULL, 'Navy Blue Backpack', 4, '', 'Navy blue', 'A navy laptop backpack with two zippered front pockets and padded straps.', 'Unlabeled bag.', 'Central Library',
  DATE_SUB(CURDATE(), INTERVAL 1 DAY), 3, 3, 2, 'AVAILABLE', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 0 DAY), NULL, DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO item_images (item_id, submission_id, file_path, original_filename, mime_type, file_size) VALUES
 (NULL, 1, 'seed-1.jpg', 'demo-1.jpg', 'image/jpeg', 115911),
 (NULL, 2, 'seed-15.jpg', 'demo-15.jpg', 'image/jpeg', 76946),
 (NULL, 3, 'seed-3.jpg', 'demo-3.jpg', 'image/jpeg', 204437),
 (NULL, 5, 'seed-17.jpg', 'demo-17.jpg', 'image/jpeg', 53291),
 (1, 4, 'seed-4.jpg', 'demo-4.jpg', 'image/jpeg', 133528),
 (2, 6, 'seed-5.jpg', 'demo-5.jpg', 'image/jpeg', 83515),
 (3, NULL, 'seed-6.jpg', 'demo-6.jpg', 'image/jpeg', 59236),
 (4, NULL, 'seed-16.jpg', 'demo-16.jpg', 'image/jpeg', 206918),
 (5, NULL, 'seed-14.jpg', 'demo-14.jpg', 'image/jpeg', 73116),
 (6, NULL, 'seed-11.jpg', 'demo-11.jpg', 'image/jpeg', 69343),
 (7, NULL, 'seed-7.jpg', 'demo-7.jpg', 'image/jpeg', 168062),
 (8, NULL, 'seed-9.jpg', 'demo-9.jpg', 'image/jpeg', 104120),
 (9, NULL, 'seed-10.jpg', 'demo-10.jpg', 'image/jpeg', 75419),
 (10, NULL, 'seed-12.jpg', 'demo-12.jpg', 'image/jpeg', 90068),
 (11, NULL, 'seed-13.jpg', 'demo-13.jpg', 'image/jpeg', 81178),
 (12, NULL, 'seed-8.jpg', 'demo-8.jpg', 'image/jpeg', 76877),
 (13, NULL, 'seed-2.jpg', 'demo-2.jpg', 'image/jpeg', 91684),
 (13, NULL, 'seed-18.jpg', 'demo-18.jpg', 'image/jpeg', 46806);

INSERT INTO return_records (item_id, receiving_person_name, receiving_register_number, handed_over_by_admin_id, handover_date, handover_time, notes, created_at) VALUES
 (4, 'Demo Student Four', 'DEMO-REG-1004', 3, DATE_SUB(CURDATE(), INTERVAL 6 DAY), '11:40', 'Demo handover at the library desk.', DATE_SUB(NOW(), INTERVAL 6 DAY));

INSERT INTO custody_logs (item_id, action_type, performed_by_admin_id, new_location_id, description, event_timestamp)
 SELECT id, 'RECEIVED', received_by_admin_id, storage_location_id, 'Physical receipt confirmed.', received_at FROM found_items;
INSERT INTO custody_logs (item_id, action_type, performed_by_admin_id, new_location_id, description, event_timestamp)
 SELECT id, 'STORAGE_ASSIGNED', received_by_admin_id, storage_location_id, 'Secured in assigned storage.', received_at FROM found_items;
INSERT INTO custody_logs (item_id, action_type, performed_by_admin_id, description, event_timestamp)
 SELECT id, 'ITEM_PUBLISHED', responsible_admin_id, 'Listing published.', published_at FROM found_items WHERE published_at IS NOT NULL;
INSERT INTO custody_logs (item_id, action_type, performed_by_admin_id, previous_location_id, description, event_timestamp) VALUES
 (4, 'RETURNED', 3, 2, 'Physical handover at library desk.', DATE_SUB(NOW(), INTERVAL 6 DAY)),
 (5, 'ARCHIVED', 4, NULL, 'Retained as an archived item.', DATE_SUB(NOW(), INTERVAL 30 DAY));

INSERT INTO activity_logs (admin_user_id, action_type, entity_type, entity_id, description, timestamp)
 SELECT NULL, 'SUBMISSION_CREATED', 'FOUND_ITEM_SUBMISSION', id, CONCAT('Submitted ', submission_reference, ': ',item_name), submitted_at FROM found_item_submissions;
INSERT INTO activity_logs (admin_user_id, action_type, entity_type, entity_id, description, timestamp)
 SELECT selected_admin_id, 'RECEIPT_CONFIRMED', 'FOUND_ITEM_SUBMISSION', id, CONCAT('Physical receipt confirmed for ', submission_reference), received_confirmation_at FROM found_item_submissions WHERE submission_status = 'CONFIRMED';
INSERT INTO activity_logs (admin_user_id, action_type, entity_type, entity_id, description, timestamp)
 SELECT received_by_admin_id, 'ITEM_REGISTERED', 'FOUND_ITEM', id, CONCAT('Registered ',item_code,': ',item_name), created_at FROM found_items;
INSERT INTO activity_logs (admin_user_id, action_type, entity_type, entity_id, description, timestamp)
 SELECT c.performed_by_admin_id, c.action_type, 'FOUND_ITEM', c.item_id, CONCAT(i.item_code,' — ',c.description), c.event_timestamp FROM custody_logs c JOIN found_items i ON i.id=c.item_id;
INSERT INTO activity_logs (admin_user_id, action_type, entity_type, entity_id, description, timestamp) VALUES
 (4,'SUBMISSION_REJECTED','FOUND_ITEM_SUBMISSION','5','Duplicate of SUB-000002 retained for history.',DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO id_counters (name, `last_value`) VALUES ('item_code', 13), ('submission_ref', 6), ('location_code', 5);
INSERT INTO app_settings (setting_key, setting_value) VALUES
 ('siteName', 'Campus Lost & Found'),
 ('collegeName', 'Demo Institute of Technology'),
 ('supportEmail', 'lostfound@campus.example'),
 ('defaultOfficeHours', 'Mon–Fri, 10:00 AM – 5:00 PM'),
 ('maxImageSizeMb', '5'), ('maxImagesPerSubmission', '5'),
 ('publicNotice', 'Contact the listed administrator to arrange an in-person pickup.');
COMMIT;
