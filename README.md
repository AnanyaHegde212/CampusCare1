# CampusCare_New

A clean, independent rebuild of the uploaded CampusCare Spring Boot application. The original archive/project was not edited. Generated Maven `target` output and workspace-specific metadata were excluded; source code, tests, templates, static assets, Maven wrapper scripts, and the existing Maven configuration were carried into this new project.

## Technology

- Java 21
- Spring Boot and Maven
- Spring MVC, Thymeleaf, Spring Security, Bean Validation
- Spring Data JPA / Hibernate
- MySQL
- Local file storage for attachments

## What's included

- Student registration, login, dashboard, grievance submission, tracking, verification, resolve/reopen workflow
- College and hostel administrator dashboards, priority assignment, SLA deadline calculation, status updates and evidence upload
- Department-admin dashboard with department-scoped access
- Super Admin dashboard and existing analytics endpoint
- Independent reviewer workflow for confidential administrative grievances
- Attachment access checks, reviewer/accused-person separation, anonymous-submission display handling
- Status-history persistence for new submissions and workflow transitions
- Scheduled SLA escalation
- Optional email notifications; SMS adapter retained in its existing mock/log-only form
- Original Thymeleaf pages and styling retained, including legacy pages/routes that were still present in the source
- Existing automated test source files retained under `src/test`

## Before running

1. Install **JDK 21** and **MySQL Server**.
2. Install VS Code and the **Extension Pack for Java**. The Spring Boot Dashboard extension is optional.
3. Open the `CampusCare_New` folder (the folder containing `pom.xml`) in VS Code.
4. Make sure MySQL is running.

The default database is intentionally named `campuscare_new`, not `campuscare`, so the new application does not write to the original project's default database by accident. MySQL must allow the configured user to create this database, or you can create it yourself:

```sql
CREATE DATABASE campuscare_new
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

## Configure environment variables

`application.properties` contains no database or mail password. Spring Boot does **not** automatically load a `.env` file, so copy `.env.example` to `.env`, edit it, and load the values into the terminal process before launching the app.

### Windows PowerShell

From the project folder:

```powershell
Copy-Item .env.example .env
notepad .env
Get-Content .env | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object {
    $parts = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($parts[0].Trim(), $parts[1].Trim(), 'Process')
}
```

For a simple local setup, set `DB_USERNAME` and `DB_PASSWORD` in `.env` to your own MySQL credentials. You can also set them directly in the current PowerShell session:

```powershell
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = 'your-local-mysql-password'
$env:DB_URL = 'jdbc:mysql://localhost:3306/campuscare_new?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
```

### macOS / Linux

```bash
cp .env.example .env
# Edit .env and enter your local MySQL credentials.
set -a
source .env
set +a
```

Do not commit `.env` or share real credentials. `.env.example` is safe to keep as a template.

## First Super Admin account

Public registration creates **Student** accounts only. The project no longer creates predictable administrator usernames/passwords automatically.

To create the first Super Admin, set these variables for the first startup:

```text
BOOTSTRAP_ADMIN_ENABLED=true
BOOTSTRAP_ADMIN_USERNAME=campuscare-admin
BOOTSTRAP_ADMIN_PASSWORD=<a unique password of at least 12 characters>
BOOTSTRAP_ADMIN_NAME=<administrator display name>
BOOTSTRAP_ADMIN_EMAIL=<administrator email>
```

Start the app once. The account is saved with a BCrypt password hash. Then set `BOOTSTRAP_ADMIN_ENABLED=false` and restart. The bootstrap runner will not overwrite an existing username.

### Create department administrators and independent reviewers

Public registration intentionally creates Student accounts only. To create each administrator without ever storing a plaintext password:

1. Register one dedicated account per administrator at `/signup`, using that person's own unique username and a strong private password. Registration hashes the password with the application's existing BCrypt `PasswordEncoder`.
2. In MySQL, promote only the intended account and assign its fixed server-side department. Use the exact username created at signup.
3. Repeat for each configured department. Do not reuse one account for multiple departments, and do not create shared/default credentials.

The application currently recognises these academic department values: `CSE`, `ISE`, `ECE`, `EEE`, `AIML`, `AIDS`, `MECH`, and `CIVIL`.

```sql
-- Separate Hostel Admin account
UPDATE users
SET role = 'ROLE_DEPT_ADMIN', department = 'HOSTEL', academic_department = NULL
WHERE username = '<HOSTEL_ADMIN_USERNAME>';

-- One separate account for each academic department
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'CSE'
WHERE username = '<CSE_ADMIN_USERNAME>';
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'ISE'
WHERE username = '<ISE_ADMIN_USERNAME>';
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'ECE'
WHERE username = '<ECE_ADMIN_USERNAME>';
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'EEE'
WHERE username = '<EEE_ADMIN_USERNAME>';
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'AIML'
WHERE username = '<AIML_ADMIN_USERNAME>';
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'AIDS'
WHERE username = '<AIDS_ADMIN_USERNAME>';
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'MECH'
WHERE username = '<MECH_ADMIN_USERNAME>';
UPDATE users SET role = 'ROLE_DEPT_ADMIN', department = 'ACADEMICS', academic_department = 'CIVIL'
WHERE username = '<CIVIL_ADMIN_USERNAME>';

-- Independent reviewer account (not a department administrator)
-- Existing Infrastructure and IT department-admin routes remain supported
UPDATE users
SET role = 'ROLE_DEPT_ADMIN', department = 'INFRASTRUCTURE', academic_department = NULL
WHERE username = '<INFRA_ADMIN_USERNAME>';
UPDATE users
SET role = 'ROLE_DEPT_ADMIN', department = 'IT', academic_department = NULL
WHERE username = '<IT_ADMIN_USERNAME>';

-- Independent reviewer account (not a department administrator)
UPDATE users
SET role = 'ROLE_INDEPENDENT_REVIEWER', department = NULL, academic_department = NULL
WHERE username = '<REVIEWER_USERNAME>';
```

Replace every placeholder with a real registered username before executing. These statements do not change the BCrypt password hashes. `users.username` remains unique, and application authorization reads the department assignment from the database; browser request values cannot change it. An academic admin with no `academic_department` assignment is denied access. A Hostel Admin with an academic assignment is also denied access.

**Login:** each administrator signs in at `/login` with the exact username and password chosen during signup. The dashboard is selected from the stored role and department: Hostel Admin → Hostel dashboard; CSE/ISE/ECE/EEE/AIML/AIDS/MECH/CIVIL Admin → College dashboard filtered to that department; Infrastructure/IT Department Admin → existing generic department dashboard; Super Admin → Super Admin dashboard; Independent Reviewer → Reviewer dashboard. Super Admin is denied the Hostel, College, and Department Admin operational routes.

Do not set roles using the public signup form, put credentials in source code, or store plaintext passwords. Super Admin bootstrap remains configured separately through the environment variables above.

## Optional resolver contacts

The old startup SQL contained a destructive `DELETE FROM resolver` and embedded contact details. It has been removed. The new app does not erase or seed resolver contacts at startup. To enable ordinary resolver alerts, add your own active resolver records to the `resolver` table after the application has created the schema. The table fields correspond to `full_name`, `email`, `phone_no`, `department`, `sub_category`, and `active`.

Example (replace the placeholders with approved contacts):

```sql
INSERT INTO resolver (full_name, email, phone_no, department, sub_category, active)
VALUES ('Hostel Resolver', 'resolver@example.edu', '0000000000', 'HOSTEL', 'General', true);
```

Use `COLLEGE` for a college resolver. Contact information is not included in the source code.

## Run in VS Code

Open **Terminal → New Terminal** in VS Code and run the command for your operating system.

**Windows:**

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**

```bash
./mvnw clean test
./mvnw spring-boot:run
```

On first use, Maven Wrapper may download the configured Maven distribution; that requires internet access. If the wrapper script is not executable on macOS/Linux, run `chmod +x mvnw` once.

Open `http://localhost:8080` in a browser. The login page is at `/login` and student registration is at `/signup`.

## Configuration reference

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL` | JDBC connection URL | `jdbc:mysql://localhost:3306/campuscare_new?...` |
| `DB_USERNAME` / `DB_PASSWORD` | MySQL credentials | `root` / empty (supply your local database password through the environment) |
| `JPA_DDL_AUTO` | Hibernate schema mode | `update` |
| `SERVER_PORT` | HTTP port | `8080` |
| `MAIL_ENABLED` | Enable outgoing SMTP mail | `false` |
| `MAIL_HOST` / `MAIL_PORT` | SMTP server | `smtp.gmail.com` / `587` |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | SMTP credentials | empty |
| `SMS_ENABLED` | Enable redacted mock SMS log entries only | `false` |
| `BOOTSTRAP_ADMIN_*` | One-time Super Admin setup | disabled / empty |
| `UPLOAD_DIR` | Attachment storage directory | `uploads/` |
| `MAX_FILE_SIZE` / `MAX_REQUEST_SIZE` | Upload limits | `5MB` / `10MB` |

`JPA_DDL_AUTO=update` is convenient for the first local setup and preserves existing tables/rows while applying compatible schema changes. Back up an existing database before pointing this new application at it. Do not use `create` or `create-drop` for an existing database.

## Notifications and external services

- Email is disabled by default. Set `MAIL_ENABLED=true` and configure SMTP credentials to send real email.
- The SMS adapter is mock/logging only. Set `SMS_ENABLED=true` to emit a redacted mock log entry; it does not contact Fast2SMS or any live provider. A real provider integration still needs implementation and testing.
- Scheduled SLA escalation runs every 15 minutes. It requires the application to remain running and ordinary resolver/admin contact records to be configured.

## Database and data migration notes

The existing user, grievance, attachment, and status-history tables and their relationships are retained. With the default `JPA_DDL_AUTO=update`, Hibernate adds only the columns required for these enhancements:

| Table | Added column | Purpose |
|---|---|---|
| `users` | `academic_department` | Fixed academic scope for `ROLE_DEPT_ADMIN` accounts (the existing `department` value remains `ACADEMICS`). |
| `grievances` | `reviewer_only` | Distinguishes the existing confidential Independent Reviewer workflow from a general shared administrative complaint. |
| `grievances` | `shared_admin_claimed_by` | Stores the first department-admin username to take ownership of a shared administrative record. |
| `grievances` | `version` | JPA optimistic-lock version to reject stale concurrent updates. |
| `grievance_status_history` | `updated_by` | Stores the username/actor responsible for a status-history event. |

No existing user, grievance, attachment, or history row is intentionally deleted or copied. Existing administrative grievance rows with `reviewer_only` set to `NULL` are treated as reviewer-only (fail-closed), so earlier confidential complaints do not become visible to department admins after the update. You may explicitly backfill the old records after taking a database backup:

```sql
UPDATE grievances
SET reviewer_only = TRUE
WHERE grievance_type = 'ADMINISTRATIVE' AND reviewer_only IS NULL;
```

The new student grievance form defaults the Independent Reviewer-only option to checked. A student may deliberately uncheck it for a general administrative issue; the app then stores one canonical record, makes that same record visible in each configured department-admin queue, and lets the first department admin who processes it claim it. Other department admins can still see the shared item but cannot also process it. Concurrent stale writes return HTTP 409 rather than silently overwriting the winning update. Administrative records that remain reviewer-only continue to be available only in the Independent Reviewer workflow, subject to the existing accused-person exclusion.

Historical status-history entries keep their existing data; their new `updated_by` value is `NULL` because the responsible user cannot be reconstructed reliably. New status events record the actor. Priority assignments continue to use the existing `PriorityAuditLog.changedBy` audit record.

The default new database keeps the app isolated from the previous project's `campuscare` database. To use existing application data, back up the database first, then deliberately set `DB_URL` to that database. Keep `JPA_DDL_AUTO=update` for compatible schema adjustment and review the resulting schema before switching production traffic. Do not use `create` or `create-drop` with an existing database. Before promoting an existing generic `ACADEMICS` administrator, assign its correct `academic_department` value based on the actual account owner; the app deliberately does not guess which department that legacy account should receive.

## Validation status / known limitations

- The rebuild received static source, template, configuration, route, and security checks in the provided workspace.
- I attempted `./mvnw -q test` (which includes test compilation and main-source compilation). The wrapper could not download its configured Maven 3.9.16 distribution from Maven Central in this workspace, so Maven did not start. A separate Maven compile/test run, live database migration, and browser end-to-end test could not be completed here. Run the commands above on a machine with Maven Central access before deployment.
- Existing automated test files are retained. New tests cover academic department scoping, cross-department denial, shared-record claiming, legacy confidential defaults, status-history actors, and Super Admin/Student controller guards. They are **not represented as passed** until `mvnw clean test` completes successfully in an environment where Maven can be downloaded.
- No real SMTP account, SMS provider, live MySQL instance, or browser session was available for live integration testing here.
