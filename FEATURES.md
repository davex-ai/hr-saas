# Backend Features — Implementation Checklist

High-priority subset for the HR SaaS backend. Deferred items listed at the end.

## Phase 1 — Schema & Enums (DONE)

- [x] `User` entity: `dateOfBirth`, `address`, `emergencyContactName`,
      `emergencyContactPhone`, `profilePictureUrl`, `deletedAt`, `deletedBy`
- [x] `UserStatus` enum: `TERMINATED`
- [x] `Company` entity: `logoUrl`, `address`, `phone`, `timezone`,
      `currency`, `annualLeaveDays` (default 18), `workStartTime`, `workEndTime`
      (defaults 09:00 / 17:00)
- [x] New `Notification` entity: `id`, `companyId`, `userId`, `type`, `message`,
      `isRead`, `createdAt`
- [x] Tables auto-created via Hibernate `ddl-auto: update` (no Flyway change)

## Phase 2 — Employee Profile & Account (DONE)

- [x] `PUT /api/employee/me` — update phone, address, emergency contact,
      profile picture URL, date of birth (`ProfileUpdateRequest` DTO)
- [x] `PUT /api/employee/change-password` — verify current password, encode new,
      revoke refresh tokens (`ChangePasswordRequest` DTO)
- [x] `POST /api/upload/profile-picture` — accept `{ "imageUrl": "..." }`,
      return `{ "imageUrl": "..." }` (URL-only, no file storage)
- [x] `POST /api/admin/employees/{id}/resend-invitation` — delete pending
      invitations, issue new token + email

## Phase 3 — Employee Self-Service Reads (DONE)

- [x] `GET /api/employee/leave-balance` — `{ annual, used, remaining }`
      (used = approved ANNUAL days this year)
- [x] `GET /api/employee/attendance-summary` — `{ present, absent, late, overtime }`
- [x] `GET /api/employee/attendance/calendar?year=&month=` — per-day
      `{ date, status, checkIn, checkOut }`
- [x] `GET /api/employee/dashboard` — profile, today's attendance, leave balance,
      unread notifications count, pending leave count

## Phase 4 — Admin (DONE)

- [x] `GET /api/admin/dashboard` — totals, active/inactive, present/absent/on
      leave today, pending leaves, department count
- [x] `GET /api/admin/company` / `PUT /api/admin/company` — logo, name, address,
      phone, timezone, currency, annual leave days, work hours
- [x] `GET /api/admin/employees` — filters: `search`, `department`, `status`,
      `jobTitle` (Specification, excludes soft-deleted)
- [x] `DELETE /api/admin/employees/{id}` — soft delete (`deletedAt`/`deletedBy`)
- [x] `PATCH /api/admin/employees/{id}/activate`
- [x] `PATCH /api/admin/employees/{id}/suspend`
- [x] `PATCH /api/admin/employees/{id}/terminate` (status -> TERMINATED)

## Phase 5 — Notifications (DONE)

- [x] `GET /api/notifications` — current user's, newest first
- [x] `PATCH /api/notifications/{id}/read`
- [x] Auto-create notification when admin reviews a leave request

## Phase 6 — Docs & Frontend (DONE)

- [x] Update `hr-saas/README.md` API docs
- [x] Add service functions to `Frontend/src/api.js`

## Deferred (future work)

- [ ] Employee documents CRUD (#4)
- [ ] Announcements CRUD (#8)
- [ ] Audit logs (#13)
- [ ] Reports + exports (CSV + Excel only) (#14, #15)
- [ ] Holidays CRUD (#16)
- [ ] Job titles CRUD (#17)
- [ ] Employee + department statistics (#22, #23)

## Verification

- [x] `mvn clean compile` passes (Maven 3.9.16 downloaded to temp, Java 21)
- [ ] Manual curl/UI smoke test of new endpoints
