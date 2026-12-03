# Notification Feature

## 1. Purpose
Handles outbound transactional emails and tamper-proof, purpose-scoped one-time passcodes (OTPs) for customer registration and password resets.

## 2. Endpoints / Entrypoints
- `EmailService.sendEmail(EmailDTO)` — Synchronous SMTP dispatch via `JavaMailSender`.
- `EmailService.sendEmailAsync(EmailDTO)` — Virtual-thread non-blocking dispatch with error logging.
- `EmailService.sendOTP(String, OtpPurpose)` — Generates an OTP and dispatches it asynchronously, rolling back the OTP if SMTP fails.
- `OtpService` — `generateOtp`, `verifyOtp`, `consumeVerifiedEmail`, `clearOtp`.

## 3. Data Flow
1. Domain services construct an `EmailDTO` and call `EmailService.sendEmailAsync` (or `sendOTP`).
2. `EmailService` submits tasks to a shared virtual-thread `MAIL_EXECUTOR`.
3. `OtpService` stores `OtpEntry` records in purpose-isolated `ConcurrentHashMap` stores (`REGISTRATION`, `PASSWORD_RESET`).

## 4. Business Rules & Edge Cases
- **OTP Generation:** Uses `SecureRandom` for 6-digit codes with a 5-minute TTL; duplicate requests before expiry return `"OTP already sent"`.
- **Attempt Lockout:** Five failed `verifyOtp` attempts invalidate and evict the OTP entry.
- **Purpose Isolation:** Password-reset OTPs never mark an email as verified for customer registration (`consumeVerifiedEmail`).
- **Bounded Memory:** Stores evict expired entries when reaching `MAX_ENTRIES` (`10_000`).
