# CampusFind — Campus Lost & Found Management System

A portable Java 17 / Spring Boot 3 / MySQL 8 web application. The browser uses HTML5, CSS and vanilla JavaScript with Fetch. **One Spring Boot JAR serves both the pages and the REST API.** The MySQL database and the private photo directory hold the persistent state. No frontend build process, separate web server, CDN or student account is required.

## What the system does

1. **Finders** hand an item to a registered staff member, then enter the details at `/submit-found-item.html`. One to five photos are required. The response contains a permanent `SUB-…` reference. A submission is not public.
2. **Administrators** sign in at `/admin-login.html`, open Pending Submissions, review the item and photos, confirm physical receipt and secure storage, and record the actual time and private location. Registration allocates an `ITEM-…` code. Staff can also register a physical item handed directly to their office.
3. A received item is visible only after a staff member publishes it. **Visitors** use `/found-items.html` to search, filter, inspect photos and find the responsible staff member's current phone number, office and hours. They call or visit that staff member directly.
4. Ownership checks and the physical handover happen **in person**, not on this website. Staff record the completed handover in Item Returns. The public listing and photos become unavailable, while the identity of the original receiver, custody trail, return record and audit history are retained.

## Quick start with Docker Compose

Requirements: Docker Engine or Docker Desktop with Compose v2, internet for the initial image build, a free local port (default `8080`). Run all commands from the unzipped project root.

1. Copy `.env.example` to `.env`. Choose separate strong random values for `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD` and `SEED_ADMIN_PASSWORD`; set `SEED_ADMIN_EMAIL` to your own administrator login address. The admin password must contain at least 12 characters and no more than 72 UTF-8 bytes. Choose an IANA time zone such as `Asia/Kolkata` for `CAMPUS_TIME_ZONE`. Keep the file private. There is no preconfigured working password.
2. Choose **one** first start:

   **Empty installation** (creates the first administrator and 12 categories; no fictional records):

   ```sh
   docker compose up -d --build
   ```

   **Demonstration installation** (on a new volume, includes the fictional inventory and photos):

   ```sh
   docker compose -f docker-compose.yml -f docker-compose.demo.yml up -d --build
   ```

3. Check `docker compose ps` and `docker compose logs -f app`. Visit [http://localhost:8080/](http://localhost:8080/) and [Admin Login](http://localhost:8080/admin-login.html). Check `/api/health` for `ok: true`.

The database is internal to Compose. The app is bound to the loopback interface. `mysql-data` and `item-photos` persist across `docker compose down` and `up`. **Never remove the volumes to perform an upgrade.** The Docker MySQL image runs initialization scripts only when the volume is empty. Use a separate Compose project name (`-p campus-demo`) for disposable demonstrations.

## Manual installation with Maven

### Requirements and project layout

- Install JDK **17** or later, set `JAVA_HOME`, add `$JAVA_HOME/bin` to `PATH`, and check `java -version`.
- Install Apache Maven **3.9+**, add its `bin` folder to `PATH`, and check `mvn -version` uses the intended JDK.
- Install and start **MySQL Community Server 8.x** and its command-line client. `mysql --version` should identify MySQL 8. Maven supplies Connector/J.
- For the prebuilt JAR you need only a Java 17+ runtime, MySQL 8, and the deployment files in this source project.

```text
backend/                  Maven module (pom.xml, Java sources, resources and JUnit tests)
frontend/                 HTML pages, admin pages, local CSS, fonts, artwork and JavaScript
database/                 schema.sql, grants.sql, sample-data.sql and fictional photographs
docs/                     REST reference and data model
tests/                    Optional external HTTP and browser acceptance clients
Dockerfile                Multi-stage Java 17 build, non-root runtime
docker-compose*.yml       Standard deployment and optional demo overlay
.env.example              Non-secret configuration template
```

Keep `frontend/` and `database/` beside `backend/` during the Maven build. Maven bundles the frontend under `classpath:/static/` and demo photos under the **non-public** `classpath:/demo/`. The resulting executable JAR can be run from another directory without the source files.

### 1. Create the database

Use a new database on a local development MySQL server, not a production database. As the MySQL DBA, from the project root:

```sh
mysql -u root -p < database/schema.sql
# Optional: execute only ONCE, on an empty demonstration installation before first startup.
mysql -u root -p < database/sample-data.sql
```

The supplied schema creates and selects `campus_lost_found`. It does not drop tables and is not a migration tool for older installations. For an existing system, back up the database and photo directory and prepare a reviewed migration before starting the new version.

Create an independent database account. For example, on MySQL 8.0.18+ run the following inside `mysql -u root -p` (MySQL will display the generated password once):

```sql
CREATE USER 'campus_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
```

Store that generated value in your secrets manager for `DB_PASSWORD`. Apply **only to this dedicated account** the limited privileges in `database/grants.sql`; that script resets the account's existing grants. The file uses the Docker network host `%`. For a local-only account use the matching host, for example:

```sh
sed "s/@'%'/@'localhost'/g" database/grants.sql | mysql -u root -p
```

On Windows, replace the host suffix in a local copy before running the SQL in MySQL Workbench or via `SOURCE`. If using a remote database, restrict the host to the application server, use a verified TLS connection, and adjust `DB_URL` accordingly. Never run the application as MySQL root.

### 2. Configure the environment

Spring Boot reads **environment variables**, not an implicit `.env` file. Configure them in your IDE, service manager, or secret store. For a trusted, shell-compatible private `.env` in Bash: `set -a; source .env; set +a`. For Compose, `.env` is loaded automatically. Do not commit this file. Prefer single quotes around values with shell metacharacters when using Bash or Compose.

| Variable | Purpose / default |
| --- | --- |
| `DB_URL` | Defaults to a local development connection to `localhost:3306/campus_lost_found`. Override for other hosts, ports and TLS. |
| `DB_USERNAME` | `campus_app` (manual deployment) |
| `DB_PASSWORD` | Required database user password |
| `MYSQL_ROOT_PASSWORD` | MySQL initialization in Compose only; never passed to the app container |
| `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD` | Required only on first start, including demo installation. The login is initialized once using BCrypt. |
| `CAMPUS_TIME_ZONE` | `UTC` by default. Set before first use and keep consistent; receipt and handover fields are campus wall time. |
| `SERVER_PORT` | Default `8080` |
| `UPLOAD_DIR` | Private persistent directory, default `uploads` relative to the process working directory. Use an absolute path on a durable volume for manual deployment. Compose uses `/app/uploads`. |
| `SESSION_TTL_HOURS` | Default 12 hours. Set to a positive integer. |
| `COOKIE_SECURE` | `false` for localhost over HTTP. Set to `true` when using HTTPS. |

### 3. Build and run

```sh
mvn -f backend/pom.xml clean package
java -jar backend/target/campus-lost-found-1.0.0.jar
```

Alternatively, `mvn -f backend/pom.xml spring-boot:run`. To use the separately supplied executable, replace the second command with `java -jar campus-lost-found.jar` after configuring MySQL and the environment. Wait for Spring Boot startup and open [http://localhost:8080](http://localhost:8080). Do not open the HTML directly in a file browser.

### 4. Set up the campus office

- Log in with the bootstrap email and password you set. Change the password in **Settings** and remove the bootstrap credentials from the running environment on the next restart. They do not reset existing accounts.
- On an empty installation, the initial account starts private. In **Settings → My profile**, complete the department, designation, official phone, building, floor and office/cabin number; enable the public contact checkbox and save. Your login address is not a public email address. Add further public staff contacts in **Admin / Faculty**. Only explicitly enabled administrator accounts can sign in.
- Add at least one active **Storage Location**. A public contact and active category are needed for submissions; a valid location is required for physical intake. Review contact hours, site notice and upload limits in Settings.
- Use **Pending Submissions** for items already recorded by finders. Use **Register item** only for physical items received without a submission. Do not create both records for the same item.

## Administration

| Module | Functions |
| --- | --- |
| Dashboard | Eight database counts, recent and pending work, status and category breakdowns, occupancy, recent activity and shortcuts |
| Pending Submissions | Search and filter by recipient or disposition, inspect photos and private finder information, edit, add notes, reject with a reason, confirm physical intake |
| Found Items Inventory | Search by name or ID, filter by category/contact/storage/status/date, sort, paginate, register, maintain text and photos, move, publish, unpublish, return, archive, view history |
| Admin / Faculty | Search by name and department, add portal users or contact-only profiles, edit public contacts, activate/deactivate and explicitly transfer open responsibility |
| Storage Locations | Add/edit, inspect occupied locations and their histories, assign or move items, deactivate empty locations |
| Item Returns | Paginated in-custody inventory, physical collection form and historical return register |
| Categories | Add, edit, inspect usage and deactivate without breaking historical links |
| Reports & Analytics | Date/category filters, monthly incoming and outgoing counts, inventory trends, by category, custodian and location, private item/return CSV downloads |
| Activity Logs | Read-only chronological audit trail with action and text filters |
| Settings | Profile, public office details, password, application notice, office hours, photo limits, account and storage links, logout |

## Architecture and security

HTML5/CSS/vanilla JS → Fetch → Spring MVC REST controllers → transactional Spring services → Spring Data JPA / Hibernate with parameterized JDBC read projections → MySQL 8 InnoDB. Spring Security checks protected pages and APIs, with BCrypt password hashes and opaque, expiring HttpOnly sessions. Only the SHA-256 digest of a session ID is persisted. Every state-changing request requires Spring's CSRF header. See [REST reference](docs/API.md) and [database and lifecycle](docs/DATABASE.md).

Photos are limited to 1–5 files and default to 5 MB each. Administrators can reduce the count or change the size to 1–10 MB. JPG/JPEG, PNG and WEBP files are decoded with Java ImageIO and the TwelveMonkeys WebP reader. The server validates dimensions (up to 25 MP, maximum edge 12,000 pixels) and re-encodes pixels to a bounded JPEG with a random name, stripping original metadata. Do not put `UPLOAD_DIR` inside the web root. Public media requests are checked against current availability and are not publicly cached. Originals attached to a submission remain in its private history if staff replace that listing's picture. Keep sensitive details out of photographs and public descriptions.

For a real deployment, do not load sample data. Use HTTPS, a private database network, restricted credentials and file permissions, regular updates, gateway rate limits, and a backup/restore procedure covering both MySQL and `UPLOAD_DIR`. Do not publish administrator reports. Configure an appropriate institutional retention policy for private records.

## Verification

The regular build runs eight database-independent JUnit tests. Enable the ninth test against a fresh **disposable demo** database with the same environment as the app:

```sh
RUN_MYSQL_TESTS=true mvn -f backend/pom.xml test
```

The integration test exercises a two-photo intake, receipt, publication, movement, handover, private media and historical records. Its transaction rolls back. The optional external clients below **write data** and intentionally change the test password temporarily, so run each against its own fresh disposable demo database. Never run them against campus data. Both expect the original `SEED_ADMIN_EMAIL` and `SEED_ADMIN_PASSWORD` to be available in the test process and only target localhost.

```sh
# With the Java server running and Node 22+ available as a test client only:
RUN_MYSQL_TESTS=true BASE_URL=http://127.0.0.1:8080 node tests/api-e2e.mjs
# On a separate fresh demo instance, with Playwright and Chromium installed:
RUN_MYSQL_TESTS=true BASE_URL=http://127.0.0.1:8080 node tests/browser.cjs
```

The optional clients need no frontend build. The API client has no dependencies outside the test runtime. For the browser client, install Playwright 1.66 and its Chromium binary in a disposable test directory, or set `PLAYWRIGHT` to the absolute path of the installed Playwright module. The browser client uses separate desktop admin and mobile visitor contexts.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| First startup fails | Verify JDK/Maven versions, MySQL 8 connectivity, table grants, the email address, and that the initial password is set and meets length rules. Hibernate validates the schema; it never silently creates it. |
| Empty site or unavailable submission form | A fresh installation has no listings and no enabled public staff profiles. Configure the initial office, or use a new demo database. |
| `401` / `403` | Sign in again or refresh and retry. Allow first-party cookies and same-origin requests. Use `COOKIE_SECURE=false` only for local HTTP. Use the CSRF header for API writes. |
| `409` | A duplicate submission, already-processed receipt/return, occupied storage address or assigned administrator cannot be changed as requested. Refresh the record and inspect its history. |
| Images refused or missing | Verify the actual file format, size, and number of files. Check directory permissions and the volume mount. A non-public listing's URL is intentionally unavailable to visitors. |
| Dates appear offset | Configure a consistent `CAMPUS_TIME_ZONE` on every app instance. Demo SQL uses the database clock. |
| Compose did not import sample data | Initialization scripts only run against a new volume. Choose a separate project name and port, not an existing data volume. |
| Frontend not found in JAR | Rebuild with the original `backend/`, `frontend/` and `database/photos/` layout, using `mvn -f backend/pom.xml clean package`. |
