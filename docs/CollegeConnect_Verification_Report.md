# CollegeConnect Backend Verification Report

## Automated tests

The complete Maven Surefire reports were refreshed after the migration assertions were corrected.

- Total: 85
- Passed: 85
- Failed: 0
- Errors: 0
- Skipped: 0

The suite was executed through `mvn clean test`. Maven reports confirm the migration assertions now pass and no Surefire report contains a failure or error.

## MySQL 8 verification

Not externally verified because no MySQL 8 host, credentials, or approved test database were available.

Verified locally:

- The application and test configuration use MySQL-compatible Flyway migrations.
- H2 test migrations apply V1–V7 successfully.
- V1–V7 ordering and latest migration are asserted in application tests.
- Entity validation and transaction integration tests pass in H2.

Not claimed:

- MySQL 8 connection.
- Real RDS or local MySQL schema creation.
- Physical foreign key/index inspection.
- Real database concurrency verification.

## REST API audit

Controllers implement role-scoped routes under `/api/admin/**`, `/api/professor/**`, `/api/student/**`, `/api/parent/**`, plus public authentication and WhatsApp webhook routes.

Findings:

- Profile routes are `/api/admin/me`, `/api/professor/me`, `/api/student/me`, and `/api/parent/me`.
- The README must describe these actual paths rather than `/api/*/profile`.
- Supporting-document list endpoints exist for Parent/Professor/Admin absence and leave cases.
- Attendance, workflow, academic, notification, marks, and student/parent self-service routes are implemented.
- JWT security and role matchers are present.
- Request DTO validation is used on login and mutable request bodies.
- Unauthorized route behavior is covered by security configuration and integration tests.

## Postman

- Collection: [CollegeConnect.postman_collection.json](./CollegeConnect.postman_collection.json)
- Environment: [CollegeConnect.postman_environment.json](./CollegeConnect.postman_environment.json)

Set `baseUrl`, run Login, and copy the access token response into `jwtToken`.

## External requirements

- MySQL 8 credentials and an isolated test database.
- Real WhatsApp Cloud API credentials and approved templates.
- Meta webhook endpoint and HMAC test payload.
- AWS account permission for deployment.
- College timing and policy values for scheduled jobs.
