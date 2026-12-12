# LibraSphere — Complete End-to-End Project Verification Report

**Date:** 2026-12-12  
**Workspace:** `e:\LMS`  
**Build Artifact:** `target/libra-sphere-1.0.0.jar`  
**Java / Spring Boot:** JDK 25.0.1 compiling for Java 21 (`<maven.compiler.release>21</maven.compiler.release>`), Spring Boot 3.5.3  
**Database Verified:** MySQL 8.0.46 (`librasphere-mysql` Docker container on `127.0.0.1:3307`, InnoDB, `utf8mb4_unicode_ci`)

---

## 1. Project Structure Verification — **PASS**
- **Backend packages under `src/main/java/com/librasphere/`:** `config`, `security`, `controller`, `service`, `repository`, `entity` (+ `entity.enums`), `dto`, `mapper`, `exception`, `validation`, and `LibraSphereApplication.java`.
- **Migrations & Config:** `src/main/resources/db/migration/V1__init_schema.sql`, `V2__seed_defaults.sql`, `application.properties`, `application-dev.properties`.
- **Frontend Static Resources (`src/main/resources/static/`):** All 24 HTML pages (`index.html`, `login.html`, `register.html`, `catalog.html`, `book-details.html`, `notifications.html`, `profile.html`, `access-denied.html`, `404.html`, `admin/*`, `librarian/*`, `member/*`), `css/app.css`, `js/api.js`, `js/layout.js`, `js/charts.js`.
- **No prohibited stack technologies present:** Verified zero Python, Node.js backend, React/Angular/Next.js, PostgreSQL, SQLite, H2, or LLM/RAG components.

## 2. Java & Spring Boot Build Result — **PASS**
- Executed `mvn -B clean verify` with `RUN_MYSQL_IT=true`:
  - Compiled **98** main source files and **8** test files targeting Java 21.
  - Packaged `E:\LMS\target\libra-sphere-1.0.0.jar`.
  - Result: **`BUILD SUCCESS`** (25/25 tests passed, 0 failures, 0 errors, 0 skipped).

## 3. MySQL Connection Result — **PASS**
- Connected HikariCP + MySQL Connector/J to **MySQL 8.0.46** (`jdbc:mysql://127.0.0.1:3307/librasphere?useUnicode=true&characterEncoding=UTF-8&connectionCollation=utf8mb4_unicode_ci&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false`) using environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`).
- Executed direct `SELECT`, `INSERT`, `UPDATE`, and `DELETE` smoke operations on `authors` inside `librasphere` (`Command exited with code 0`).
- **Note on local Windows MySQL port 3306:** A pre-existing local MySQL Server 8.0 service listens on port `3306`, whose credentials were not provided; therefore, the project's `docker-compose.yml` MySQL 8.0 container was started on port `3307` (`DB_PORT=3307`) for live verification.

## 4. Database Schema Verification — **PASS**
- Inspected `information_schema.TABLES` and `flyway_schema_history`:
  - Flyway migrations `1 (init schema)` and `2 (seed defaults)` recorded `success = 1`.
  - All 17 application tables (`app_users`, `audit_logs`, `authors`, `book_authors`, `book_copies`, `book_loans`, `books`, `categories`, `fine_payments`, `fines`, `library_settings`, `members`, `notifications`, `publishers`, `reservations`, `roles`, `user_roles`) + `flyway_schema_history` verified with **`ENGINE=InnoDB`** and **`TABLE_COLLATION=utf8mb4_unicode_ci`**.
  - **23** foreign key constraints verified in `information_schema.TABLE_CONSTRAINTS`.
  - Hibernate `spring.jpa.hibernate.ddl-auto=validate` passed on startup and integration tests.

## 5. Authentication Verification — **PASS**
- **Admin login (`admin` / `Admin@12345`):** PASS (HTTP 200, session cookie `LIBRASPHERE_SESSION`, `passwordHash` excluded).
- **Librarian login (`librarian` / `Librarian@12345`):** PASS (HTTP 200).
- **Member login (`member` / `Member@12345`):** PASS (HTTP 200, returns `memberCode` `MEM-2026-0001`, `address`, `dateOfBirth`).
- **Invalid credentials:** PASS (HTTP 401).
- **Member self-registration (`/api/v1/auth/register`):** PASS (HTTP 201, strictly assigns `ROLE_MEMBER` only).
- **Logout (`/api/v1/auth/logout`):** PASS (invalidates session; subsequent `/api/v1/auth/me` returns HTTP 401).

## 6. API Testing Results — **PASS**
Verified live HTTP responses across all 14 REST API groups and OpenAPI:
- `/api/v1/auth` (`/csrf`, `/login`, `/register`, `/me`, `/logout`, `/profile`): **PASS**
- `/api/v1/users`: **PASS** (HTTP 200 for Admin; HTTP 403 for Librarian/Member)
- `/api/v1/members`: **PASS** (CRUD, search, status toggle)
- `/api/v1/books`: **PASS** (search, filter, details, CRUD, archive, duplicate ISBN 409, PNG cover upload 201 & invalid upload 400)
- `/api/v1/authors`, `/api/v1/categories`, `/api/v1/publishers`: **PASS**
- `/api/v1/copies`: **PASS** (add copies, status update `AVAILABLE`/`DAMAGED`)
- `/api/v1/loans`: **PASS** (issue, double-issue block 400, return preview, return, already-returned block 400, renew, renewal-blocked-by-reservation 400)
- `/api/v1/reservations`: **PASS** (create FIFO #1, duplicate block 400, auto-promotion to `READY_FOR_PICKUP`, cancel releases copy)
- `/api/v1/fines`: **PASS** (overdue generation, overpayment block 400, partial/full payment, payment history)
- `/api/v1/notifications`: **PASS** (list, unread count, mark read, read-all)
- `/api/v1/dashboard` (`/staff`, `/member`): **PASS**
- `/api/v1/reports` (all 9 endpoints + 8 CSV `/export` types): **PASS** (17/17 HTTP 200)
- `/api/v1/settings`, `/api/v1/audit-logs`, `/v3/api-docs`, `/swagger-ui/index.html`: **PASS** (HTTP 200)

## 7. Book Management Results — **PASS**
- Created book with 1 initial barcoded copy, rejected duplicate ISBN (`409 Conflict`), edited metadata, added a 2nd physical copy, updated copy status to `DAMAGED`, searched by title + category + `availableOnly=true`, archived book after closing loans/reservations, uploaded & served PNG cover image (`HTTP 200`), and rejected non-image text file (`HTTP 400`).

## 8. Member Management Results — **PASS**
- Registered member (`MEM-2026-...`), verified profile fields, suspended membership, verified borrowing blocked while suspended (`400 Bad Request`), reactivated membership, and retrieved member loan history.

## 9. Issue and Return Results — **PASS**
- Issued available copy (`@Transactional` + `PESSIMISTIC_WRITE`), blocked double-issuing the same physical copy (`400 Bad Request`), previewed return with waiting-reservation detection, processed return (closing loan as `RETURNED` and promoting waiting reservation), and rejected returning an already-returned loan (`400 Bad Request`).
- Verified by unit tests (`CirculationServiceTest`) and live API calls.
- **Note:** Exceeding member borrowing limit (`maxBorrowLimit`) is verified in `CirculationServiceTest.issueBookBlockedWhenBorrowLimitReached` (PASS); not separately triggered against live MySQL via 5 consecutive checkouts.

## 10. Reservation Results — **PASS** (with Scheduled Expiry noted)
- Verified FIFO queue creation when 0 copies are available, duplicate active reservation rejection (`400`), renewal blocking when another member holds a waiting reservation (`400`), automatic promotion to `READY_FOR_PICKUP` upon return, and copy release upon cancellation.
- **Note:** `ScheduledMaintenanceService.expireReadyReservations` was inspected and exists in code; time-elapsed background job execution after 48 hours was **NOT TESTED** live in real time.

## 11. Fine Management Results — **PASS**
- Simulated a 3-day overdue loan in MySQL (`due_date = NOW() - 3 days`) and processed return via `POST /api/v1/loans/return`:
  - Verified automatic `UNPAID` fine creation (`3 * $1.50 = $4.50`).
  - Verified overpayment rejected (`400 Bad Request`).
  - Recorded partial payment (`$1.50` -> `PARTIALLY_PAID`) and remaining balance payment (`$3.00` -> `PAID`), confirming 2 entries in `payments` history.

## 12. Frontend Verification — **PARTIAL (HTTP Serving PASS / Chrome DevTools GUI BLOCKED)**
- **Live HTTP Serving of All Frontend Assets:** **PASS** — Verified all 24 HTML pages, `/css/app.css`, `/js/api.js`, `/js/layout.js`, `/js/charts.js`, and `/swagger-ui/index.html` return `HTTP 200` from the live Spring Boot server (`30/30`).
- **Live Browser Automation (Chrome DevTools):** **BLOCKED** — `browser` subagent could not attach to Google Chrome because remote debugging is not enabled (`DevToolsActivePort` missing at `C:\Users\dheer\AppData\Local\Google\Chrome\User Data\DevToolsActivePort`). Consequently, interactive DOM rendering, chart visual layout, and browser console inspection in a live Chrome window were not executed.

## 13. Responsive Design Verification — **PARTIAL (Static CSS Audit PASS / Live Browser Viewport Check BLOCKED)**
- Static CSS audit identified and fixed inline fixed-width grid on `book-details.html` (`.book-detail-layout` collapses to `1fr` below `760px`).
- Live Chrome viewport checks at `1280px`, `768px`, and `390px` remain **BLOCKED** until Chrome remote debugging is enabled.

## 14. Security Testing — **PASS**
- Verified via `SecurityAccessTest` (7 MockMvc tests) and live `qa_live_suite.ps1`:
  - Unauthenticated API requests return `401 Unauthorized`.
  - Mutating `POST` without `X-XSRF-TOKEN` returns `403 Forbidden`.
  - `ROLE_MEMBER` blocked (`403`) from `/api/v1/users`, `/api/v1/settings`, `/api/v1/audit-logs`, `/api/v1/loans/issue`, `/librarian/issue-book.html`, and `/admin/settings.html`.
  - `ROLE_LIBRARIAN` allowed on `/api/v1/dashboard/staff` (`200`) and blocked (`403`) from `/api/v1/users`.
  - `ROLE_MEMBER` allowed on shared role-aware pages (`/librarian/loans.html`, `/librarian/reservations.html`, `/librarian/fines.html`).
  - Passwords stored as BCrypt hashes (`strength=12`), never returned in DTOs.

## 15. Maven Test Results — **PASS**
Command: `mvn -B clean verify` (`RUN_MYSQL_IT=true` against MySQL 8.0.46)
- `MySqlIntegrationTest`: **1/1 PASS**
- `SecurityAccessTest`: **7/7 PASS**
- `AuthServiceTest`: **3/3 PASS**
- `CatalogServiceTest`: **4/4 PASS**
- `CirculationServiceTest`: **4/4 PASS**
- `DashboardServiceTest`: **1/1 PASS**
- `ReservationAndFineServiceTest`: **2/2 PASS**
- `IsbnValidatorTest`: **3/3 PASS**
- **Total:** **25 run, 0 failed, 0 errors, 0 skipped.**

## 16. Bugs Discovered
1. **MySQL Connector/J Charset Error:** `application.properties` specified `characterEncoding=utf8mb4`, which threw `Unsupported character encoding 'utf8mb4'` in `ConnectionImpl` on Java 21+/Connector/J.
2. **Member 403 on Shared Role-Aware Pages:** `SecurityConfig` matched `/librarian/**` with `hasAnyRole("ADMIN", "LIBRARIAN")`, blocking `ROLE_MEMBER` from sidebar links `/librarian/loans.html`, `/librarian/reservations.html`, and `/librarian/fines.html`.
3. **Member Profile Address/DOB Wipe Risk:** `AuthUserResponse` omitted `address` and `dateOfBirth`, so `profile.html` did not prefill them and saving profile could overwrite `address` with `null`.
4. **Reports CSV Export Mapping Mismatch:** `ReportService.exportCsv` lacked `most-borrowed` and `categories` cases, causing `admin/reports.html` to fall back to `circulation` CSV.
5. **Mobile Overflow on Book Details:** `book-details.html` used inline `grid-template-columns:240px 1fr` without a mobile media-query breakpoint.
6. **Unhandled Spring Web Exceptions Returning 500:** `GlobalExceptionHandler` lacked explicit handlers for `HttpMediaTypeNotAcceptableException`, `HttpRequestMethodNotSupportedException`, `HttpMessageNotReadableException`, and `NoResourceFoundException` (e.g., `/favicon.ico`), causing them to log as `500` instead of `406`/`405`/`400`/`404`.

## 17. Bugs Fixed
All 6 discovered bugs were fixed directly in the codebase and verified:
- Updated `spring.datasource.url` in `src/main/resources/application.properties` to `characterEncoding=UTF-8&connectionCollation=utf8mb4_unicode_ci`.
- Permitted `ROLE_MEMBER` on `/librarian/loans.html`, `/librarian/reservations.html`, and `/librarian/fines.html` in `SecurityConfig.java` (verified by new `SecurityAccessTest.memberAllowedOnSharedPagesButForbiddenFromStaffPages` and live HTTP `200`).
- Added `address` and `dateOfBirth` to `AuthDtos.AuthUserResponse`, `EntityMapper`, `AuthServiceTest`, and `profile.html` (verified live on `/api/v1/auth/me`).
- Added `most-borrowed` and `categories` CSV export cases to `ReportService.java` and updated `admin/reports.html` (verified HTTP `200` on both CSV downloads).
- Replaced inline grid on `book-details.html` with responsive `.book-detail-layout` in `app.css`.
- Added explicit `400`/`404`/`405`/`406` handlers to `GlobalExceptionHandler.java` (verified `/favicon.ico` returns `404` cleanly).

## 18. Remaining Issues
- **Live Chrome DevTools GUI Inspection:** Could not connect to Chrome (`DevToolsActivePort` ENOENT).
- **Scheduled Maintenance 48h Expiry:** `ScheduledMaintenanceService` was not waited on over real-time 48h/24h intervals; `expireReadyReservations` and `markOverdueLoans` are verified by code inspection.
- **GitHub Remote Sync:** Fixes made during this QA pass are verified locally in `e:\LMS` and have not yet been committed/pushed to GitHub (`origin/main`).

## 19. Actual Application Startup Status — **PASS**
- **MySQL Container (`librasphere-mysql`):** Running and `healthy` on `127.0.0.1:3307`.
- **Spring Boot Server:** Running on port `8080` (`Started LibraSphereApplication in 13.583 seconds`), serving static UI, REST APIs, and Swagger UI.

## 20. Overall Project Readiness — **READY (Backend, MySQL & APIs Verified; Manual Browser Visual Check Recommended)**
LibraSphere builds cleanly, passes all 25 automated tests including live MySQL 8 integration, enforces Spring Security + CSRF + RBAC, and passes all 41 live end-to-end API/workflow checks and 30/30 HTTP asset checks.
