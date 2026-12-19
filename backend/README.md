# CollegeConnect Backend

This folder contains the CollegeConnect Spring Boot backend implementation through the project delivery phases. Core roles, workflows, reports, notification outbox, WhatsApp integration, and AWS deployment preparation are implemented. Final external verification still requires real database, WhatsApp, DNS, certificate, and AWS infrastructure access.

## Approved implementation sequence

The repository does not define Phases 7 and 8. For this implementation, the user-approved working scope is:

- **Phase 6:** Authenticated workflow foundations and attendance capture/correction.
- **Phase 7:** Absence explanations, advance leave requests, and supporting documents.
- **Phase 8:** CIE/SEE marks, reports, and notification preferences, outbox delivery, and recovery.

These are delivery groupings of the approved SRS requirements, not additional college policy decisions. Open Decisions in the SRS remain configurable or deferred; they must not be replaced with invented production rules.

## Requirements

- JDK 21
- Maven 3.6.3 or later
- MySQL 8.0.16 or later for local application runs (enforced `CHECK` constraints are used)

## Database setup

The application expects a MySQL database/schema to exist. Flyway applies versioned table migrations when the application starts; it does not create the MySQL database/schema itself. Hibernate is configured to validate the migrated schema and will not create or alter tables.

**Important:** Do not point the application at a non-empty or shared database until you have inspected it and made a backup. Flyway will attempt to create the CollegeConnect tables in the configured schema. It does not drop existing data, but existing tables with the same names can cause migration failure.

The first migration is `src/main/resources/db/migration/V1__initial_schema.sql`. Do not edit a migration after it has been applied to a shared database; add a new versioned migration for subsequent schema changes.

Create the empty database using your MySQL administration tool or SQL client. For example, only if `collegeconnect` does not already exist:

```sql
CREATE DATABASE collegeconnect
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;
```

Do not run this command if you already created the database. If that database already contains tables or data, inspect it and make a backup before using it. The migration creates tables and constraints inside the database configured by `DB_URL`; it does not alter credentials or select another database.

## Run the test suite

From this directory, run:

```powershell
mvn test
```

Tests activate the `test` profile, apply the Flyway migration to an in-memory H2 database in MySQL compatibility mode, and ask Hibernate to validate that the mapped entities match the resulting schema. H2 is test-only; the application runtime uses MySQL.

## Run the application locally

Set the connection settings in your PowerShell session. Substitute values from your local MySQL setup; do not put real passwords in this file or commit them.

```powershell
$jwtSecretBytes = New-Object byte[] 32
$jwtRandom = [Security.Cryptography.RandomNumberGenerator]::Create()
$jwtRandom.GetBytes($jwtSecretBytes)
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($jwtSecretBytes)
$jwtRandom.Dispose()
$env:DB_URL = "jdbc:mysql://localhost:3306/collegeconnect"
$env:DB_USERNAME = "<your-local-mysql-username>"
$env:DB_PASSWORD = "<your-local-mysql-password>"
mvn spring-boot:run
```

The JWT secret is generated locally and held only in the environment variable; keep it private and use a managed secret store outside local development. It must be Base64 that decodes to at least 32 random bytes for HS256. The configured database must exist and be reachable. Flyway applies pending migrations at startup.

### One-time development Admin password initialization

The `dev` profile has a one-time initializer for the already-provisioned account `admin.test@collegeconnect.local`. It requires `COLLEGECONNECT_ADMIN_INITIAL_PASSWORD` on its first startup, enforces a minimum of 12 characters, and stores only a BCrypt hash using the application's Spring Security `PasswordEncoder`. The account must already have role `ADMIN` and status `ACTIVE`; the initializer does not create accounts. It is not enabled in the default or `prod` profile, and it is not a public API.

The V8 migration creates a database marker. The initializer locks that marker and the target account in one transaction, updates the password, and marks initialization complete. Subsequent startups leave the password unchanged, even if the environment variable is changed or omitted. Keep this value out of source control and logs; clear it from the shell after the first successful startup. If the marker is complete, this mechanism cannot be used to rotate the password.

In Windows CMD, set a unique temporary development password (12 or more characters), along with the normal database/JWT variables, then start with the dev profile:
Replace the password and credential placeholders with your own values; do not type the angle brackets shown in the example.

```cmd
set "SPRING_PROFILES_ACTIVE=dev"
set "COLLEGECONNECT_ADMIN_INITIAL_PASSWORD=<your-private-temporary-password>"
set "DB_URL=jdbc:mysql://localhost:3306/collegeconnect"
set "DB_USERNAME=<your-local-mysql-username>"
set "DB_PASSWORD=<your-local-mysql-password>"
set "JWT_SECRET_BASE64=<your-local-base64-jwt-secret>"
mvn spring-boot:run
```

After startup completes successfully, clear the initialization secret in that CMD session with `set COLLEGECONNECT_ADMIN_INITIAL_PASSWORD=`. For Postman, send `POST {{baseUrl}}/api/auth/login` with `Content-Type: application/json` and this body, substituting the same private password you configured:

```json
{
  "loginIdentifier": "admin.test@collegeconnect.local",
  "password": "<your-private-temporary-password>"
}
```

A successful login returns an access token; use it as `Authorization: Bearer <accessToken>` for Admin routes. Do not save the password in the Postman collection or commit it to an environment file.

The login endpoint is `POST /api/auth/login` with JSON fields `loginIdentifier` and `password`. Successful Admin, Professor, and Student login returns a 15-minute Bearer access token. Parent password login is enabled only for the explicit development test account under the `dev` profile, and remains disabled otherwise. Send an access token in the `Authorization: Bearer <token>` header. Admin, Professor, Student, and Parent routes are guarded under `/api/admin/**`, `/api/professor/**`, `/api/student/**`, and `/api/parent/**` respectively. Student onboarding enforces a first-login password change; password changes increment the account credential version so previously issued tokens become unusable. Student password recovery uses a one-time email link. Refresh tokens, general logout, production Parent dashboard login, and login throttling remain deferred.

### Student onboarding and password recovery

Admins can load academic choices with `GET /api/admin/students/options`, search/filter students with `GET /api/admin/students?query=&departmentId=&semesterId=&sectionId=`, create a student with `POST /api/admin/students`, and read details with `GET /api/admin/students/{studentId}`. The create request requires the student's name, USN, official email, department, programme, semester, and section. USN is normalized to uppercase and is the login identifier. USN and non-null student email values are unique. Successful account creation sets the STUDENT role and active status, BCrypt-hashes a cryptographically random temporary password, and marks the account as requiring a first-login password change. The temporary password is never returned by an API or written to application logs.

Credential email delivery uses the encrypted `credential_email_outbox`; the email worker can only process committed rows. The temporary credential/token is AES-GCM encrypted in the outbox and cleared after successful delivery. Configure SMTP using `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and the `MAIL_SMTP_*` settings. Enable delivery with `COLLEGECONNECT_ONBOARDING_EMAIL_ENABLED=true`; set `COLLEGECONNECT_MAIL_FROM`, `COLLEGECONNECT_CREDENTIAL_ENCRYPTION_KEY_BASE64` (a secret-managed Base64 value that decodes to exactly 32 random bytes), and `COLLEGECONNECT_FRONTEND_URL`. Email delivery is disabled by default. When encryption is not configured, account creation remains available but its email status is `UNAVAILABLE`; otherwise it remains `PENDING` until delivery succeeds or exhausts retries. Admins can use the confirmed `POST /api/admin/students/{studentId}/resend-onboarding` or `POST /api/admin/students/{studentId}/reset-password` action to rotate the temporary credential and queue a new email. A reset invalidates existing tokens and requires another first-login password change.

When a student logs in with a temporary password, the returned token is restricted to `POST /api/auth/change-password`; normal role-protected APIs remain unavailable. A successful password change invalidates that token and requires a fresh login. Passwords must be at least 12 characters with uppercase and lowercase letters, a number, and a symbol.

Password recovery is available through public `POST /api/auth/forgot-password` and `POST /api/auth/reset-password` endpoints. The request response does not disclose whether an account exists. Reset tokens are stored only as SHA-256 hashes, emailed through the encrypted outbox, expire after 30 minutes, and are single-use. The React app provides the matching recovery pages. Student-owned dashboard endpoints include `GET /api/student/dashboard/profile` and `GET /api/student/notifications`; the existing self-scoped attendance report/summary and published marks endpoints supply academic data.

Passwords must be stored using the configured BCrypt `PasswordEncoder`; account onboarding must call that encoder rather than persisting a plain-text password. Login is denied unless the account status is `ACTIVE`.

### Optional development role test accounts

The `dev` profile can create `professor.test@collegeconnect.local`, `student.test@collegeconnect.local`, and `parent.test@collegeconnect.local` for local API testing when `COLLEGECONNECT_DEV_TEST_ACCOUNTS_ENABLED=true`. Set the corresponding `COLLEGECONNECT_DEV_PROFESSOR_INITIAL_PASSWORD`, `COLLEGECONNECT_DEV_STUDENT_INITIAL_PASSWORD`, and `COLLEGECONNECT_DEV_PARENT_INITIAL_PASSWORD` variables to private passwords of at least 12 characters before first creation. The initializer BCrypt-hashes new passwords, never changes an existing account's password, and rejects accounts with a conflicting role or inactive status. It also creates/reuses clearly named development-only department, programme, academic-year, semester, and section records required by the profiles. It runs only with the `dev` profile and is not an API or production account-provisioning mechanism.

On subsequent starts, the passwords are not needed if the accounts already exist. Keep the password variables out of source control and logs. The existing Admin initializer also runs in the `dev` profile; if its V8 initialization marker is still incomplete, set `COLLEGECONNECT_ADMIN_INITIAL_PASSWORD` as described above before starting.

In Windows CMD, enable the setup and set your own passwords, then start with the regular database/JWT variables:

```cmd
set "SPRING_PROFILES_ACTIVE=dev"
set "COLLEGECONNECT_DEV_TEST_ACCOUNTS_ENABLED=true"
set "COLLEGECONNECT_DEV_PROFESSOR_INITIAL_PASSWORD=<your-private-professor-password>"
set "COLLEGECONNECT_DEV_STUDENT_INITIAL_PASSWORD=<your-private-student-password>"
set "COLLEGECONNECT_DEV_PARENT_INITIAL_PASSWORD=<your-private-parent-password>"
mvn spring-boot:run
```

In Postman, sign in separately at `POST /api/auth/login` using each test account's login identifier and matching password. Use each returned token only with its matching `/api/professor/me`, `/api/student/me`, or `/api/parent/me` route. This development-only Parent password login is not available in other profiles.

Authenticated Professors can read the roster for their assigned session at `GET /api/professor/attendance/sessions/{sessionId}/roster`. Admins can read a session roster at `GET /api/admin/attendance/sessions/{sessionId}/roster`. A Professor receives `403 Forbidden` when requesting a session assigned to another Professor; a missing session returns `404 Not Found`.

Assigned Professors and session substitutes submit attendance with `POST /api/professor/attendance/sessions/{sessionId}/submit`, providing exactly one `PRESENT`, `ABSENT`, or `AUTHORIZED_LEAVE` status for every roster student. `AUTHORIZED_LEAVE` is accepted only when approved leave covers the session date; a student with approved leave cannot be submitted as an ordinary absence. The submitter must explicitly choose the authorized-leave status rather than the system silently inferring it. This conservative behavior avoids creating an incorrect absence case while the college's OD-LVE-EFFECT decision remains open. Submission is transactional and locks the session against duplicate submits. It creates absence cases and idempotent outbox events for absences; absent-notification eligibility respects active verified parent links, recorded WhatsApp opt-in/mobile verification, and the `ATTENDANCE_ABSENT` preference. The system does not send WhatsApp messages in this submission request.

Admins can submit initial attendance as an administrative override using `POST /api/admin/attendance/sessions/{sessionId}/submit`. Already-submitted records must use the correction endpoint. The operation is recorded as an `ADMIN_OVERRIDE` attendance source action and an audit-log entry.

Admins can correct submitted records using `POST /api/admin/attendance/records/{attendanceId}/corrections`; each request supplies the expected current version and a mandatory reason. Corrections can target `PRESENT` or `ABSENT`; an `ABSENT` record may also be corrected to `AUTHORIZED_LEAVE` only when approved leave covers that session date. That transition closes the absence case and writes the correction history and notification intent atomically. Correction responses and history expose previous/new status, actor account/login/role, reason, optional comment, sequence, and correction timestamp; the original submitter and submission time remain unchanged. An absence correction uses the existing `ATTENDANCE_ABSENT` preference for its corrective notification; present notifications remain off by default until the college resolves OD-NOTIFY-PRESENT. An `ABSENT` to non-absent correction cancels pending or retryable original absence intents without deleting their history; already processing or accepted deliveries cannot be recalled.

The correction path pessimistically locks pending/retryable outbox rows while cancelling them. The outbox worker claims events under a database write lock, so it cannot claim a row already cancelled by a correction. If the worker claims an event before a correction, delivery may already be in flight and an uncertain acceptance requires reconciliation. This claim/cancel race still requires database-backed integration-test verification. Correction history is available to Admins and assigned Professors. Professor corrections are disabled unless both `collegeconnect.attendance.correction.professor-enabled=true` and a policy-approved positive `collegeconnect.attendance.correction.professor-window` duration are configured.

Parents with an active verified link can view absence cases at `GET /api/parent/students/{studentId}/absence-cases`, submit explanations at `POST /api/parent/absence-cases/{caseId}/explanation`, and create/list/cancel advance leave requests under `/api/parent/leave-requests`. Students can view their own absence cases. Professors can view absence and leave cases only for assigned offerings/sessions; Admins can list and review institution-wide through `/api/admin/absence-cases` and `/api/admin/leave-requests`. Until the college configures a more specific OD-LVE-CUTOFF, leave requests are rejected for past dates or when an affected scheduled session has started; same-day requests before session start are allowed. The built-in reviewer route is Admin-only, consistent with the SRS fallback.

Supporting documents can be uploaded by linked parents to an absence case or their leave request. Parents can list, replace, and delete their own uploads; Professor downloads are limited to assigned sessions/offerings, and Admins can list and download institution-wide. Downloads require an active verified parent-child link or professor assignment as applicable and a `CLEAN` scan state. Upload, scan-result, authorized download, replacement, and deletion operations are recorded in the existing audit log; Admin audit history is available at `/api/admin/supporting-documents/{documentId}/audit`. Configure `COLLEGECONNECT_DOCUMENTS_DIRECTORY` to a private, non-web-served directory before uploads are enabled. Current validation accepts PDF, JPEG, and PNG up to the configured 5 MiB limit and checks the content signature against the declared type and extension. Uploads remain `PENDING_SCAN`; there is no automated malware scanner in this backend. An Admin records an external scan result before download is allowed. Files are never served from a static web directory.

Professors/Admins can create CIE and SEE assessments and enter marks for actively enrolled students. CIE marks are bounded by the assessment's configured maximum; SEE result values are intentionally not tied to an invented grading scheme. Admin publishes assessments, with each mark's published revision preserved in history. Marks publication creates an outbox event for each active verified parent link, or an Admin-visible `SKIPPED_NO_OPTIN` event when no such link exists. Parents with active verified links and students can read only published marks. `GET /api/student/attendance/summary` and parent/Admin student summary routes compute Present / (Present + Absent) × 100; no eligibility threshold is inferred.

Parents can read/update supported notification preferences at `/api/parent/notification-preferences`. Admin outbox monitoring is available under `/api/admin/notifications/outbox`. Manual retry requires a confirmed never-accepted event; explicit resend creates a linked event with a new key and requires a reason.

Admins can read and update global notification defaults at `/api/admin/notification-preferences/defaults`; each change requires a reason and is audited. Parent preferences include attendance absence/present/summary, leave, absence decisions/reminders, CIE, SEE, and an all-messages opt-out. The worker checks active verified links, mobile verification, WhatsApp opt-in, parent preferences, and the global defaults before sending.

Date-range attendance rows are available at `/api/admin/reports/attendance` and `/api/professor/reports/attendance`; the latter is restricted in the database query to assigned offerings/sessions. Both support CSV at `/export.csv` and section/subject summaries at `/summary?groupType=SECTION|SUBJECT`. Student and linked-parent date-range reports are available under their role-scoped routes. Reports validate the date range and reject results over 5,000 rows rather than silently truncating them.

The asynchronous outbox worker is enabled only when `WHATSAPP_ENABLED=true`. It claims rows under a database write lock, writes attempt/lease state before calling the provider, applies bounded exponential backoff, marks expired leases ambiguous rather than blindly resending, and keeps provider failures separate from the business transaction. Configure `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_API_VERSION`, and the approved-template mappings `WHATSAPP_TEMPLATE_*`. The Cloud API adapter does not report success unless Meta returns a provider message id.

Meta can verify and deliver webhook callbacks at `GET/POST /api/webhooks/whatsapp`. Configure `WHATSAPP_WEBHOOK_VERIFY_TOKEN` and `WHATSAPP_APP_SECRET`. POST requests are HMAC-SHA256 verified and stored before asynchronous processing; duplicate inbound message ids and status callbacks are deduplicated. Delivery states are reconciled monotonically, and unmatched callback events remain flagged for reconciliation. Admins can inspect unresolved webhook events at `GET /api/admin/notifications/webhooks`. Inbound STOP/START commands are accepted only from active parent accounts with verified numbers; START also requires an active verified child link.

### Remaining integration and policy blockers

- The worker, Cloud API adapter, signature-verified webhook persistence, delivery callback reconciliation, and inbound STOP/START consent handling are implemented but not Maven-verified or externally tested. No delivery is attempted unless WhatsApp is enabled and credentials/templates are configured.
- The adapter supports approved template calls and explicit `templateParameters`, but existing business-event producers do not yet provide all required child/class/subject/date context parameters. Configure only templates whose parameter shape matches the outbox payload, or complete the message-context builders before production sending.
- Inbound WhatsApp workflows for attendance, absences, marks, leave, preferences, explanations, multi-child selection, STOP/START, and private document attachment are implemented. Real Meta delivery and external webhook behavior require approved credentials and testing.
- Date-range attendance, workflow, published CIE/SEE academic, and notification delivery reports are implemented. End-of-day jobs remain configurable and require approved college timing/policy values.
- Concurrent database-backed worker claims, webhook deduplication under concurrent delivery, callback ordering, retry/resend transaction behavior, and transactional rollback behavior still require integration-test verification.
- End-of-day and daily-summary jobs are not enabled because their local times, absence window, and other relevant OD values are unresolved.
- Professor correction access stays off until both the correction-role decision and a positive correction window are configured. Other leave/absence policy defaults remain conservative and may need college approval.
- External antivirus scanning is not wired. Until an Admin records a scan outcome, supporting documents cannot be downloaded.
- Leave and absence decisions currently create outbox intent, but do not notify staff in-app or deliver parent messages.
- Parent dashboard password login remains disabled; parent APIs require a valid Parent JWT issued by an approved identity path.
- OD-ABS-WINDOW and any cutoff more specific than the SRS default are not configured, so explanation-window enforcement and configurable per-session leave cutoffs remain unresolved.
- Leave requests do not yet transition automatically to `EXPIRED`; the college must confirm when that state should apply. Document count limits are also unresolved; the current configured file-size limit is 5 MiB.
- The web client is maintained separately in the repository's `frontend/` directory; this folder contains the backend APIs.

## Support tickets

The public `POST /api/support/tickets` endpoint validates the ticket, limits each client to three submissions per 15 minutes in the running backend process, and emails the details to `COLLEGECONNECT_SUPPORT_INBOX`. It returns a ticket reference after SMTP accepts the email. Tickets are not stored in the application database; the support inbox is the ticket record.

Configure SMTP before using ticket submission. For Gmail, use an app password, not the account password:

```text
COLLEGECONNECT_SUPPORT_INBOX=chandan555gowdag@gmail.com
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your-sending-account@gmail.com
MAIL_PASSWORD=your-gmail-app-password
MAIL_SMTP_AUTH=true
MAIL_SMTP_STARTTLS_ENABLE=true
```

Keep SMTP credentials in local environment configuration and out of source control. The requested reply preference (email, SMS, or WhatsApp) is included in the ticket email. Automated ticket delivery is email-only; WhatsApp and SMS remain user-initiated contact options because no support-ticket SMS/WhatsApp provider or approved template is configured.

## Security defaults
Login, the documented actuator endpoints, and `POST /api/support/tickets` are public. The ticket endpoint has request validation and an in-memory per-client rate limit.
Admin, Professor, Student, and Parent API routes require a matching role in a valid JWT.
Unknown routes are denied by default, even when the caller has a valid token.
Tokens use HS256 and expire after 15 minutes; keep the signing secret outside source control.

To package the application:

```powershell
mvn clean package
```

## Frontend API reference

Authentication:
- `POST /api/auth/login`
- `GET /api/admin/me`, `/api/professor/me`, `/api/student/me`, `/api/parent/me`
- `POST /api/support/tickets` (public, email delivery requires SMTP configuration)

Attendance:
- `GET /api/professor/attendance/sessions/{sessionId}/roster`
- `POST /api/professor/attendance/sessions/{sessionId}/submit`
- `POST /api/admin/attendance/sessions/{sessionId}/submit`
- `POST /api/admin/attendance/records/{attendanceId}/corrections`
- `GET /api/admin/attendance/records/{attendanceId}/corrections`
- `GET /api/student/attendance/summary`
- `GET /api/parent/students/{studentId}/attendance/summary`

Absence and leave:
- `GET /api/parent/students/{studentId}/absence-cases`
- `POST /api/parent/absence-cases/{caseId}/explanation`
- `GET /api/parent/leave-requests`
- `POST /api/parent/leave-requests`
- `POST /api/parent/leave-requests/{requestId}/cancel`
- `POST /api/admin/absence-cases/{caseId}/review`
- `POST /api/admin/leave-requests/{requestId}/review`

Supporting documents:
- `POST /api/parent/absence-cases/{caseId}/documents`
- `POST /api/parent/leave-requests/{requestId}/documents`
- `GET /api/parent/supporting-documents/{documentId}`
- `GET /api/admin/supporting-documents/{documentId}`
- `GET /api/professor/supporting-documents/{documentId}`
- `POST /api/parent/supporting-documents/{documentId}/replacement`
- `DELETE /api/parent/supporting-documents/{documentId}`
- `POST /api/admin/supporting-documents/{documentId}/scan-result`
- `GET /api/admin/supporting-documents/{documentId}/audit`

Marks and reports:
- `POST /api/admin/cie/assessments/{assessmentId}/publish`
- `POST /api/admin/see/assessments/{assessmentId}/publish`
- `GET /api/student/marks`
- `GET /api/parent/students/{studentId}/marks`
- `GET /api/admin/reports/attendance`
- `GET /api/professor/reports/attendance`
- `GET /api/admin/reports/workflows`
- `GET /api/professor/reports/workflows`

Notifications:
- `GET /api/parent/notification-preferences`
- `PUT /api/parent/notification-preferences`
- `GET /api/admin/notifications/outbox`
- `POST /api/admin/notifications/outbox/{eventId}/retry`
- `POST /api/admin/notifications/outbox/{eventId}/resend`
- `POST /api/admin/notifications/outbox/{eventId}/reconcile`
- `GET /api/webhooks/whatsapp`
- `POST /api/webhooks/whatsapp`

Required environment variables:
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `JWT_SECRET_BASE64`
- `COLLEGECONNECT_DOCUMENTS_DIRECTORY`
- `COLLEGECONNECT_CORS_ALLOWED_ORIGINS`
- `WHATSAPP_ENABLED`
- `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`
- `WHATSAPP_API_VERSION`, `WHATSAPP_APP_SECRET`, `WHATSAPP_WEBHOOK_VERIFY_TOKEN`
- Approved `WHATSAPP_TEMPLATE_*` mappings

## AWS deployment preparation

The repository includes a container and ECS task template at `../deploy/aws/ecs-task-definition.json` and `Dockerfile`. They require an existing VPC, RDS MySQL database, ECR repository, ECS execution/task roles, Secrets Manager values, CloudWatch log group, EFS file system, and load balancer configuration.

No AWS resources are created by this repository. Replace placeholder values only after the operator approves the target AWS account and resources. The task starts WhatsApp delivery disabled and keeps database credentials and JWT/WhatsApp secrets in Secrets Manager.

Before deployment:

1. Create a dedicated RDS MySQL database and allow ECS tasks to connect from their security group.
2. Create Secrets Manager secrets and grant ECS task and execution role access.
3. Create an encrypted EFS file system for private supporting documents and configure its security group and mount targets.
4. Build and push the JAR/container image from the `backend` directory.
5. Register the ECS task definition after replacing placeholders.
6. Attach an HTTPS Application Load Balancer and restrict the webhook endpoint and public routes through Security Groups/WAF as approved.
7. Validate H2 tests and MySQL-backed integration tests before enabling WhatsApp delivery.

## File guide

| File | Purpose |
| --- | --- |
| `pom.xml` | Maven project definition: Spring Boot parent, Java version, runtime dependencies, and test dependencies. Spring Boot's dependency management selects compatible library versions. |
| `src/main/java/com/collegeconnect/CollegeConnectApplication.java` | Application entry point. `@SpringBootApplication` enables component scanning and Spring Boot auto-configuration; `SpringApplication.run` creates and starts the application context. |
| `src/main/java/com/collegeconnect/entity/BaseEntity.java` | Shared generated primary key mapping for persistent domain entities. |
| `src/main/java/com/collegeconnect/entity/` | JPA mappings for academic structure, accounts/profiles, sessions/attendance, leave, marks/history, documents, notifications, and audit. Each entity maps one logical record type; associations use lazy foreign-key relationships. |
| `src/main/resources/db/migration/V1__initial_schema.sql` | Initial, versioned MySQL schema: tables, foreign keys, uniqueness, checks, and query indexes. Flyway applies it once per database. |
| `src/main/resources/application.yml` | Runtime configuration. MySQL connection values come only from environment variables. Flyway runs migrations; Hibernate validates but does not generate schema. |
| `src/test/resources/application-test.yml` | Test-only H2 datasource configuration, isolating tests from a real MySQL database. |
| `src/test/java/com/collegeconnect/CollegeConnectApplicationTests.java` | Smoke test that checks Spring context startup, migration execution, and JPA schema validation using the test profile. |
| `.gitignore` | Excludes Maven output, IDE metadata, and local secret files from version control. |

## Dependency overview

- `spring-boot-starter-web`: Spring MVC and JSON-based REST foundations.
- `spring-boot-starter-data-jpa`: Spring Data repository and Hibernate ORM foundation for the Phase 4 entity mappings.
- `spring-boot-starter-security`: Spring Security foundation. Custom login, JWT handling, and role permissions are Phase 5 work.
- `spring-boot-starter-validation`: request validation foundation for later API DTOs.
- `spring-boot-starter-actuator`: operational health and information endpoints.
- `mysql-connector-j`: MySQL JDBC driver used at runtime.
- `flyway-core` and `flyway-mysql`: versioned SQL migrations for the MySQL schema.
- `spring-boot-starter-test`: JUnit, Spring test support, and Mockito for tests.
- `h2`: in-memory database for tests only.

## Configuration notes

- `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` are required for a normal application run. There are deliberately no credential defaults.
- `spring.jpa.hibernate.ddl-auto: validate` prevents the application from silently creating or changing database structure; Flyway migrations define the schema.
- Flyway migrations are the schema source of truth. Do not combine them with Hibernate `create`, `create-drop`, or `update` modes.
- `spring.jpa.open-in-view: false` avoids keeping a database session open through web response rendering.
- Hibernate JDBC timestamps use UTC. College-local date/time display and scheduling will be handled in the relevant domain/integration phases.
- Spring Security's starter applies its default security behavior until Phase 5 replaces it with the approved authentication and authorization configuration.

## Persistence model overview

The model is based on the approved [Phase 2 architecture and ER model](../docs/CollegeConnect_Architecture_ERD_v1.1.md). `USER_ACCOUNT` is separate from role profiles. Enrollment connects students to subject offerings. A session snapshots its roster, and attendance is unique for each session/student pair. Attendance corrections and mark revisions are append-only histories. Supporting documents must belong to exactly one leave request or absence case. The notification outbox records WhatsApp send intent separately from send attempts and provider delivery status.

Database foreign keys enforce record existence and several important uniqueness rules. Rules that depend on multiple records or college policy (for example parent links must be verified/active, a leave request must target the student's own sessions, or an outbox source must match its student) must also be checked by the service layer in their respective later phases. Attendance status, role, workflow status, notification categories, and CIE/SEE policy values remain strings rather than hard-coded closed enums while the SRS Open Decisions are unresolved.

## Planned package boundaries

As implementation progresses, source packages will follow the approved Phase 2 architecture: `controller`, `dto`, `service`, `repository`, `entity`, `config`, `security`, `exception`, `integration`, `validation`, and `notification`. Packages are introduced as needed rather than created empty.
