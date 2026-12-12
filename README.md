# LibraSphere — Smart Library Management System

LibraSphere is a production-style, full-stack Library Management System built with **Java 21**, **Spring Boot**, **Spring Security**, **Spring Data JPA / Hibernate**, **Flyway**, **MySQL 8.x**, and a responsive **HTML5 / CSS3 / Vanilla JavaScript (ES6+)** SaaS interface served on the same origin.

---

## Table of Contents

1. [Project Overview](#project-overview)
2. [Key Features](#key-features)
3. [Technology Stack](#technology-stack)
4. [Architecture Diagram](#architecture-diagram)
5. [MySQL Database Schema & ER Diagram](#mysql-database-schema--er-diagram)
6. [REST API Overview](#rest-api-overview)
7. [Screenshots](#screenshots)
8. [Database Installation & Environment Configuration](#database-installation--environment-configuration)
9. [Running the Application](#running-the-application)
10. [Demo Accounts (`dev` profile)](#demo-accounts-dev-profile)
11. [Testing Instructions](#testing-instructions)
12. [Future Enhancements](#future-enhancements)

---

## Project Overview

LibraSphere models real-world library operations with transactional integrity, concurrency-safe physical copy tracking, role-based access control (`ADMIN`, `LIBRARIAN`, `MEMBER`), configurable institutional policies, and real-time operational reporting backed strictly by MySQL 8.x.

---

## Key Features

- **Role-Based Security & Authentication**
  - Three roles: `ROLE_ADMIN`, `ROLE_LIBRARIAN`, `ROLE_MEMBER` (public self-registration strictly assigns `ROLE_MEMBER`).
  - BCrypt password hashing (`strength = 12`), HTTP-only `LIBRASPHERE_SESSION` cookie, CSRF token protection (`X-XSRF-TOKEN`), session fixation protection, and profile/password management.
- **Admin & Librarian Dashboards**
  - Live MySQL-backed KPIs (books, total/available/issued copies, members, active reservations, overdue loans, outstanding fines).
  - Date-range filtering (`Today`, `Last 7 Days`, `Last 30 Days`, custom date range), interactive SVG monthly issued-vs-returned chart, category distribution breakdown, most borrowed books, recent audit events, and recent circulation transactions.
- **Book Catalog & Physical Copy Inventory**
  - ISBN-10/ISBN-13 format validation and duplicate ISBN prevention.
  - Multi-author & publisher resolution, cover image upload (PNG/JPEG/WebP up to 5 MB with magic-byte validation), archiving/restoring, and safe deletion guards.
  - Individual physical copies (`book_copies`) with unique copy codes, barcodes, shelf locations, and statuses (`AVAILABLE`, `ISSUED`, `RESERVED`, `LOST`, `DAMAGED`).
- **Transactional Circulation (Issue, Return, Renew)**
  - `@Transactional` operations with `@Lock(LockModeType.PESSIMISTIC_WRITE)` on `book_copies`, `members`, and `book_loans` to prevent double-issuing and negative available counts.
  - Validates membership status/expiry, borrowing quota, and unpaid fine thresholds.
  - Automatic overdue day calculation and fine creation on return.
  - Renewal limits enforced and blocked when another member has an active reservation.
- **FIFO Book Reservation Queue**
  - Allows reserving books when no physical copy is available, prevents duplicate active reservations per member/book, maintains FIFO queue positions, automatically promotes the next waiting member upon return (`READY_FOR_PICKUP`) with configurable expiry, and recompacts queues on cancellation.
- **Fine Management & Desk Payments**
  - Decimal (`DECIMAL(10, 2)`) fine ledger supporting `UNPAID`, `PARTIALLY_PAID`, `PAID`, and `WAIVED` statuses, library desk payment recording (`CASH`, `CARD_COUNTER`, `BANK_TRANSFER`), and payment history.
- **In-App Notification System & Scheduled Maintenance**
  - Automated notifications for book issuance, returns, due-soon reminders, overdue notices, reservation confirmations, pickup readiness, fine assessments, and expiring memberships.
- **Reports & Analytics**
  - Inventory, monthly circulation, most borrowed books, popular categories, most active members, overdue loans, fine collection, and reservation reports with CSV export and print styling.

---

## Technology Stack

| Layer | Technology |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 3.5.3, Spring Web, Spring Data JPA, Hibernate ORM, Spring Security, Bean Validation, Springdoc OpenAPI |
| **Database** | MySQL 8.x (InnoDB, `utf8mb4`), MySQL Connector/J, Flyway (`flyway-mysql`) |
| **Frontend** | HTML5, CSS3 (Light & Dark themes), Vanilla JavaScript (ES6+ `fetch()`) |
| **Testing & Build** | Maven 3.9+, JUnit 5, Mockito, Spring Security Test (`MockMvc`) |

---

## Architecture Diagram

```text
+-------------------------------------------------------------------+
|               Browser UI (HTML5 + CSS3 + Vanilla JS)              |
|  Landing | Catalog | Dashboards | Circulation | Fines | Reports   |
+---------------------------------+---------------------------------+
                                  | Same-Origin REST + CSRF + Session Cookie
                                  v
+-------------------------------------------------------------------+
|                   Spring Boot Web & Security Layer                |
|  SecurityFilterChain (BCrypt, CSRF, RBAC) | @RestController /v1   |
+---------------------------------+---------------------------------+
                                  | DTOs & Bean Validation
                                  v
+-------------------------------------------------------------------+
|                     Business Service Layer                        |
|  CatalogService | CirculationService | ReservationService         |
|  FineService | MemberService | DashboardService | ReportService   |
+---------------------------------+---------------------------------+
                                  | Spring Data JPA + Pessimistic Locks
                                  v
+-------------------------------------------------------------------+
|                  Hibernate ORM + Flyway Migrations                |
+---------------------------------+---------------------------------+
                                  | JDBC (mysql-connector-j)
                                  v
+-------------------------------------------------------------------+
|                   MySQL 8.x Database (InnoDB / utf8mb4)           |
+-------------------------------------------------------------------+
```

---

## MySQL Database Schema & ER Diagram

All 17 tables are created and versioned via Flyway ([V1__init_schema.sql](file:///e:/LMS/src/main/resources/db/migration/V1__init_schema.sql) and [V2__seed_defaults.sql](file:///e:/LMS/src/main/resources/db/migration/V2__seed_defaults.sql)) using `InnoDB` and `utf8mb4_unicode_ci`.

```mermaid
erDiagram
    app_users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned_to
    app_users ||--o| members : profile_of
    app_users ||--o{ notifications : receives
    app_users ||--o{ audit_logs : performs
    app_users ||--o{ library_settings : updates

    categories ||--o{ books : classifies
    publishers ||--o{ books : publishes
    books ||--o{ book_authors : written_by
    authors ||--o{ book_authors : writes
    books ||--o{ book_copies : has_copy
    books ||--o{ reservations : reserved_for

    members ||--o{ book_loans : borrows
    book_copies ||--o{ book_loans : loaned_as
    members ||--o{ reservations : places
    book_copies ||--o{ reservations : held_for

    book_loans ||--o| fines : incurs
    members ||--o{ fines : owes
    fines ||--o{ fine_payments : settled_by
```

### Tables Implemented
`app_users`, `roles`, `user_roles`, `members`, `authors`, `publishers`, `categories`, `books`, `book_authors`, `book_copies`, `book_loans`, `reservations`, `fines`, `fine_payments`, `notifications`, `audit_logs`, `library_settings`.

---

## REST API Overview

Interactive OpenAPI / Swagger UI documentation is available once the server is running at:
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

| Base Path | Purpose | Access |
| :--- | :--- | :--- |
| `/api/v1/auth` | CSRF token, login, member registration, logout, profile, password | Public / Authenticated |
| `/api/v1/users` | Staff & user account management | `ROLE_ADMIN` |
| `/api/v1/members` | Member registration, search, profile updates, suspend/reactivate | `ADMIN`, `LIBRARIAN` |
| `/api/v1/books` | Catalog search, details, similar books, CRUD, cover upload, copies | Public GET / Staff write |
| `/api/v1/authors`, `/api/v1/categories`, `/api/v1/publishers` | Catalog taxonomy endpoints | Public GET / Staff/Admin write |
| `/api/v1/copies` | Physical copy search and status updates | `ADMIN`, `LIBRARIAN` |
| `/api/v1/loans` | Issue, return preview, return, renew, loan history, `/my` | Staff / Owner |
| `/api/v1/reservations` | FIFO reservations, `/my`, cancel | Authenticated |
| `/api/v1/fines` | Fine tracking, `/my`, counter payments, waivers | Staff / Owner |
| `/api/v1/notifications` | Notifications list, unread count, mark read / read-all | Authenticated |
| `/api/v1/dashboard` | `/staff` KPIs & charts, `/member` personal overview | Role-scoped |
| `/api/v1/reports` | Operational reports & CSV export (`/export`) | `ADMIN`, `LIBRARIAN` |
| `/api/v1/settings`, `/api/v1/audit-logs` | Library policy configuration and audit trail | `ROLE_ADMIN` |

---

## Screenshots

> Add screenshots in `docs/screenshots/` after launching the application locally.

- _Landing Page & Public Catalog_ — placeholder
- _Admin Dashboard (Light & Dark Themes)_ — placeholder
- _Book Circulation (Issue & Return Desk)_ — placeholder
- _Fine Management & Reports_ — placeholder

---

## Database Installation & Environment Configuration

### Option A: Local MySQL 8.x Installation

1. Install **MySQL Server 8.x** (and optionally **MySQL Workbench 8.x**).
2. Create the database and dedicated application user:

```sql
CREATE DATABASE IF NOT EXISTS librasphere
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'librasphere_user'@'localhost'
  IDENTIFIED BY 'change_me_strong_password';

GRANT ALL PRIVILEGES ON librasphere.* TO 'librasphere_user'@'localhost';
FLUSH PRIVILEGES;
```

### Option B: Docker Compose (Local MySQL 8.0 Container)

Start a pre-configured MySQL 8.0 container using [docker-compose.yml](file:///e:/LMS/docker-compose.yml):

```bash
docker compose up -d
```

### Environment Variables

Copy [.env.example](file:///e:/LMS/.env.example) to `.env` (or export variables in your shell):

| Variable | Description | Default / Example |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile (`dev` enables dev seed data) | `dev` |
| `SERVER_PORT` | HTTP server port | `8080` |
| `DB_HOST` | MySQL host | `localhost` |
| `DB_PORT` | MySQL port | `3306` |
| `DB_NAME` | MySQL database name | `librasphere` |
| `DB_USERNAME` | MySQL username | `librasphere_user` |
| `DB_PASSWORD` | MySQL password | *(required)* |
| `APP_UPLOAD_DIR` | Directory for uploaded cover images | `./uploads/covers` |
| `APP_BOOTSTRAP_ADMIN_USERNAME` | Optional initial admin username (for non-dev bootstrap) | *(empty)* |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | Optional initial admin email | *(empty)* |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | Optional initial admin password | *(empty)* |

---

## Running the Application

1. **Build the Maven package:**
   ```bash
   mvn clean package
   ```

2. **Set environment variables (PowerShell example):**
   ```powershell
   $env:SPRING_PROFILES_ACTIVE = "dev"
   $env:DB_HOST = "localhost"
   $env:DB_PORT = "3306"
   $env:DB_NAME = "librasphere"
   $env:DB_USERNAME = "librasphere_user"
   $env:DB_PASSWORD = "your_mysql_password"
   ```

3. **Run the application:**
   ```bash
   mvn spring-boot:run
   ```
   Or run the packaged JAR:
   ```bash
   java -jar target/libra-sphere-1.0.0.jar
   ```

4. **Open in browser:**
   - Application: `http://localhost:8080`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`

---

## Demo Accounts (`dev` profile)

When `SPRING_PROFILES_ACTIVE=dev` and `APP_DEV_SEED_ENABLED=true` on an empty database, `DataSeeder` initializes sample catalog items, loans, reservations, fines, and demo accounts (using passwords from `APP_DEV_ADMIN_PASSWORD`, `APP_DEV_LIBRARIAN_PASSWORD`, and `APP_DEV_MEMBER_PASSWORD`, or the `application-dev.properties` defaults):

| Role | Username | Default Dev Password |
| :--- | :--- | :--- |
| **Admin** | `admin` | `Admin@12345` |
| **Librarian** | `librarian` | `Librarian@12345` |
| **Member** | `member` | `Member@12345` |

> In production (non-`dev` profile), demo accounts are **never** created. Use `APP_BOOTSTRAP_ADMIN_*` environment variables for initial admin provisioning.

---

## Testing Instructions

### Unit & Security Tests
Run all JUnit 5, Mockito, and Spring Security `MockMvc` tests:
```bash
mvn test
```

### MySQL Integration Test
With MySQL 8.x running and `DB_*` variables configured:
```powershell
$env:RUN_MYSQL_IT = "true"
$env:DB_HOST = "localhost"
$env:DB_PORT = "3306"
$env:DB_NAME = "librasphere"
$env:DB_USERNAME = "librasphere_user"
$env:DB_PASSWORD = "your_mysql_password"
mvn test
```

---

## Future Enhancements

- Email/SMTP delivery adapter for overdue and reservation-ready notifications.
- Barcode scanner webcam/USB HID quick-input mode on the Issue & Return pages.
- Multi-branch library support with inter-branch copy transfer tracking.
- Automated PDF receipt generation for counter fine payments.
