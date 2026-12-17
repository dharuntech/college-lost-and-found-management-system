# Database and custody rules

The authoritative DDL is `database/schema.sql` (MySQL 8.0.18+ / InnoDB / utf8mb4). `database/grants.sql` defines a DML-only application account. All generated IDs have separate numeric primary keys; codes are used for display and lookup.

```mermaid
erDiagram
  admin_users ||--|| admin_profiles : has
  admin_users ||--o{ admin_sessions : authorizes
  admin_users ||--o{ found_item_submissions : selected
  item_categories ||--o{ found_item_submissions : categorizes
  found_item_submissions o|--o| found_items : registers
  admin_users ||--o{ found_items : originally_received
  admin_users ||--o{ found_items : currently_responsible
  item_categories ||--o{ found_items : categorizes
  storage_locations ||--o{ found_items : assigned
  found_item_submissions o|--o{ item_images : submitted
  found_items o|--o{ item_images : displayed
  found_items ||--o{ custody_logs : history
  admin_users ||--o{ custody_logs : performs
  storage_locations o|--o{ custody_logs : previous_or_new
  found_items ||--o| return_records : handover
  admin_users ||--o{ return_records : handed_over_by
  admin_users o|--o{ activity_logs : actor
```

| Table | Invariants |
| --- | --- |
| `admin_users` | Unique login email, BCrypt hash for sign-in accounts, active flag, `ADMIN` / `SUPER_ADMIN` / `FACULTY`. A directory-only contact has no login credential. |
| `admin_profiles` | Unique FK to staff member. Public office and official contact are separate from the login email. |
| `admin_sessions` | Unique SHA-256 digest, administrator FK and indexed expiration. Removed on logout, deactivation or expiry cleanup. |
| `item_categories` | Unique name; deactivate instead of deleting referenced categories. |
| `storage_locations` | Unique `LOC-…` code. Full address is private. Disabled locations cannot receive items. |
| `found_item_submissions` | Unique reference and normalized submission fingerprint. Finder details, identifying notes, admin FK, submitted time and review outcome stay private. |
| `found_items` | Unique permanent `ITEM-…` code, unique optional source FK, category, immutable first receiver, current administrator, storage and lifecycle timestamps. |
| `item_images` | Unique server-generated relative filename, type, size, upload time and item and/or submission FK. Public queries return media URLs, not original names. |
| `custody_logs` | Append-only item event, performing operator, previous/new locations when applicable, description and timestamp. |
| `return_records` | At most one physical return per item, recipient and optional register number, handing staff member, date, time, notes and recording time. |
| `activity_logs` | Append-only audit event; public submissions have a null administrator ID. Indexed by time, action and related record. |
| `id_counters` | Counter name primary key with locked integer increments for item, submission and storage codes. |
| `app_settings` | Key/value settings with updated timestamps. Only explicitly public entries leave the admin portal. |

## State transitions

- `SUBMITTED` represents a finder's form, not an official inventory item. A submission's review disposition becomes `CONFIRMED` or `REJECTED`. These are not inventory states. Rejection requires a reason and preserves the form.
- Confirming receipt creates a `RECEIVED` record after active staff, valid category, private storage, receipt time, photo and physical confirmation checks. Direct counter intake uses the same registration service. The application records both the authenticated operator and the actual receiver.
- `RECEIVED → AVAILABLE` publishes. Receipt and publication can be explicitly selected in one transaction. `AVAILABLE → RECEIVED` removes a listing. Only `AVAILABLE` items with active public contacts are returned to visitors.
- `RECEIVED` or `AVAILABLE` can become `RETURNED` following a completed physical handover or `ARCHIVED` for administrative retention. Closed records cannot be edited or republished. Neither is deleted.
- Moving or reassigning an open item records the authenticated actor. An office contact edit updates public details immediately. Deactivation is blocked while open responsibility remains. Original receiving relationships and closed records never transfer.

## Transaction boundaries

The submission row is locked before review. A unique constraint also prevents multiple inventory records per source. Each human-readable code is allocated by an atomic InnoDB upsert inside the caller's transaction, followed by a read of the locked counter. The item row is locked before updates, photo changes, publication, movements and return. A unique `return_records.item_id` is the final safeguard against duplicate handovers. Registration and return include all history and audit writes in the same transaction.

Strongly typed entities handle writes. Parameterized JDBC read projections join current contacts without copying them into each item. JPA changes are flushed before JDBC read-back. Date-time values are stored as campus-local `DATETIME` values; the Java runtime uses `CAMPUS_TIME_ZONE` and direct JDBC Java-time mapping. Choose one campus zone consistently. Creation timestamps record when the event was entered, not the date of the physical event.

Upload files are written to the private configured volume, not a web directory. Files for a rolled-back transaction are cleaned up; when a managed image is detached its file is deleted only after commit. Submission originals remain linked to the private form. Back up the database and upload volume together and test a restore on a separate machine. The application principal is not granted DELETE or UPDATE on the audit and custody logs or return records.

## Fictional sample dataset

`sample-data.sql` assumes an empty installation. It inserts 5 demo contacts, 12 categories, 5 storage locations, 6 submissions and 13 inventory records: 10 available, 1 received but not published, 1 returned, 1 archived. There are 18 image associations including a second view of the backpack. The actual image resources are under `database/photos` and are packaged into the JAR privately. `ITEM-000013` demonstrates gallery navigation. `ITEM-000004` must not be publicly retrievable. No real staff, phone numbers or college affiliations are intended.
