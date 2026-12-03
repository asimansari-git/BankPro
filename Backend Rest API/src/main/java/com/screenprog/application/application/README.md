# Application Feature

## 1. Purpose
Handles public customer KYC onboarding applications and staff review/approval workflows.

## 2. Endpoints / Entrypoints
- `POST /user/register` — Submits a multipart KYC application (`ApplicationDTO` + `signature`, `image`, `card` PNG/JPEG files up to 5 MB).
- `GET /staff/get-pending-application` — Lists all `PENDING` applications for staff review.
- `POST /staff/update-applications` — Batch-updates pending applications to `VERIFIED` or `NON_VERIFIED`.

## 3. Data Flow
1. `ApplicationController.applyToBeACustomer` validates file uploads and consumes the registration email verification via `OtpService.consumeVerifiedEmail`.
2. `ApplicationService.applyCustomer` persists the `Application` and dispatches a confirmation email.
3. On approval, `ApplicationService.updateApplications` provisions `Customer` + `Users` via `CustomerService.registerCustomer` on virtual threads and emails credentials.

## 4. Business Rules & Edge Cases
- **Email Verification Gate:** `/user/register` requires a prior verified registration OTP; password-reset OTPs are rejected.
- **Upload Limits:** Only `image/png` and `image/jpeg` files up to 5 MB are accepted.
- **State Guard:** Only `PENDING` applications can be transitioned in `updateApplications`.
