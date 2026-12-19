# CollegeConnect REST API

Authentication uses `Authorization: Bearer <JWT>` for protected routes. The API is stateless and role-based.

## Authentication

| Method | URL | Role | Purpose |
|---|---|---|---|
| POST | `/api/auth/login` | Public | Login with `loginIdentifier` and `password` |
| POST | `/api/auth/change-password` | First-login token | Change temporary password; token is invalidated |
| POST | `/api/auth/forgot-password` | Public | Request a non-enumerating student reset email |
| POST | `/api/auth/reset-password` | Public | Complete single-use 30-minute reset token |
| GET | `/api/admin/me` | ADMIN | Current admin profile |
| GET | `/api/professor/me` | PROFESSOR | Current professor profile |
| GET | `/api/student/me` | STUDENT | Current student profile |
| GET | `/api/parent/me` | PARENT | Current parent profile |

## Student onboarding

| Method | URL | Role |
|---|---|---|
| GET | `/api/admin/students/options` | ADMIN |
| GET | `/api/admin/students?query=&departmentId=&semesterId=&sectionId=` | ADMIN |
| POST | `/api/admin/students` | ADMIN |
| GET | `/api/admin/students/{studentId}` | ADMIN |
| POST | `/api/admin/students/{studentId}/resend-onboarding` | ADMIN |
| POST | `/api/admin/students/{studentId}/reset-password` | ADMIN |
| GET | `/api/student/dashboard/profile` | STUDENT |
| GET | `/api/student/notifications` | STUDENT |

New accounts use the USN as the login identifier and require a first-login password change. Temporary credentials are never returned by the API. Configure SMTP and `COLLEGECONNECT_CREDENTIAL_ENCRYPTION_KEY_BASE64` before enabling onboarding email delivery; otherwise the admin API reports email as pending or unavailable.

## Attendance

| Method | URL | Role |
|---|---|---|
| GET | `/api/professor/attendance/sessions/{sessionId}/roster` | PROFESSOR |
| POST | `/api/professor/attendance/sessions/{sessionId}/submit` | PROFESSOR |
| POST | `/api/admin/attendance/sessions/{sessionId}/submit` | ADMIN |
| POST | `/api/admin/attendance/records/{attendanceId}/corrections` | ADMIN |
| GET | `/api/admin/attendance/records/{attendanceId}/corrections` | ADMIN |
| GET | `/api/student/attendance/summary` | STUDENT |
| GET | `/api/parent/students/{studentId}/attendance/summary` | PARENT |

## Absence and leave

| Method | URL | Role |
|---|---|---|
| GET | `/api/parent/students/{studentId}/absence-cases` | PARENT |
| POST | `/api/parent/absence-cases/{caseId}/explanation` | PARENT |
| GET | `/api/parent/leave-requests` | PARENT |
| POST | `/api/parent/leave-requests` | PARENT |
| POST | `/api/parent/leave-requests/{requestId}/cancel` | PARENT |
| POST | `/api/admin/absence-cases/{caseId}/review` | ADMIN |
| POST | `/api/admin/leave-requests/{requestId}/review` | ADMIN |

## Supporting documents

| Method | URL | Role |
|---|---|---|
| POST | `/api/parent/absence-cases/{caseId}/documents` | PARENT |
| POST | `/api/parent/leave-requests/{requestId}/documents` | PARENT |
| POST | `/api/parent/supporting-documents/{documentId}/replacement` | PARENT |
| DELETE | `/api/parent/supporting-documents/{documentId}` | PARENT |
| GET | `/api/parent/supporting-documents/{documentId}` | PARENT |
| GET | `/api/professor/supporting-documents/{documentId}` | PROFESSOR |
| GET | `/api/admin/supporting-documents/{documentId}` | ADMIN |
| POST | `/api/admin/supporting-documents/{documentId}/scan-result` | ADMIN |
| GET | `/api/admin/supporting-documents/{documentId}/audit` | ADMIN |

## Marks

| Method | URL | Role |
|---|---|---|
| POST | `/api/admin/cie/assessments` | ADMIN |
| POST | `/api/admin/cie/assessments/{assessmentId}/marks` | ADMIN |
| POST | `/api/admin/cie/assessments/{assessmentId}/publish` | ADMIN |
| POST | `/api/admin/see/assessments` | ADMIN |
| POST | `/api/admin/see/assessments/{assessmentId}/marks` | ADMIN |
| POST | `/api/admin/see/assessments/{assessmentId}/publish` | ADMIN |
| GET | `/api/student/marks` | STUDENT |
| GET | `/api/parent/students/{studentId}/marks` | PARENT |

## Reports

| Method | URL | Role |
|---|---|---|
| GET | `/api/admin/reports/attendance` | ADMIN |
| GET | `/api/professor/reports/attendance` | PROFESSOR |
| GET | `/api/student/reports/attendance` | STUDENT |
| GET | `/api/parent/students/{studentId}/reports/attendance` | PARENT |
| GET | `/api/admin/reports/workflows?startDate=&endDate=` | ADMIN |
| GET | `/api/professor/reports/workflows?startDate=&endDate=` | PROFESSOR |
| GET | `/api/admin/reports/academic?startDate=&endDate=` | ADMIN |
| GET | `/api/admin/reports/notifications?startDate=&endDate=` | ADMIN |

## Notifications and WhatsApp

| Method | URL | Role |
|---|---|---|
| GET | `/api/parent/notification-preferences` | PARENT |
| PUT | `/api/parent/notification-preferences` | PARENT |
| GET | `/api/admin/notification-preferences/defaults` | ADMIN |
| PUT | `/api/admin/notification-preferences/defaults/{category}` | ADMIN |
| GET | `/api/admin/notifications/outbox` | ADMIN |
| POST | `/api/admin/notifications/outbox/{eventId}/retry` | ADMIN |
| POST | `/api/admin/notifications/outbox/{eventId}/resend` | ADMIN |
| POST | `/api/admin/notifications/outbox/{eventId}/reconcile` | ADMIN |
| GET | `/api/admin/notifications/webhooks` | ADMIN |
| GET | `/api/webhooks/whatsapp` | Public Meta verification |
| POST | `/api/webhooks/whatsapp` | Public signed Meta webhook |

The webhook POST endpoint requires `X-Hub-Signature-256: sha256=<HMAC>` and is accepted only when `WHATSAPP_APP_SECRET` matches.
