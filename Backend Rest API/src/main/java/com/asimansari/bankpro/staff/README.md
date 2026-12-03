# Staff Feature

## 1. Purpose
Manages bank staff onboarding and directory queries for administrators.

## 2. Endpoints / Entrypoints
- `POST /admin/add-one-staff` — Creates a new staff member and registers `STAFF`/`USER` credentials.
- `GET /admin/get-staff/{id}` — Fetches a single staff profile as `StaffResponse`.
- `GET /admin/get-all-staff` — Returns paginated `StaffResponse` records.

## 3. Data Flow
1. `StaffController` (under `/admin/**`, restricted to `ROLE_ADMIN`) validates `StaffCreateDTO`.
2. `StaffService.addStaff` delegates credential creation to `AuthService.register` and persists `Staff` via `StaffRepository`.

## 4. Business Rules & Edge Cases
- **Unique Email:** `Staff.email` has a unique constraint and serves as the staff login username in `Users`.
- **Credential Sync:** Password hashes are stored on both `Staff` and `Users` so `AuthService` can synchronize updates.
