# Auth Feature

## 1. Purpose
Manages user credentials (`Users`), stateless JWT issuance/validation/revocation, SpEL resource ownership checks (`@securityService`), and OTP-backed registration/password-reset flows.

## 2. Endpoints / Entrypoints
- `POST /admin/login` — Authenticates credentials with rate limiting and returns a JWT + landing path.
- `POST /admin/register` — Creates an `ADMIN` user (restricted to `ROLE_ADMIN`).
- `POST /user/change-password` — Updates password for the authenticated owner and increments `tokenVersion`.
- `POST /user/forgot-pass-email` — Triggers a password-reset OTP without leaking account existence.
- `POST /user/forgot-pass-change` — Verifies reset OTP and updates password + `tokenVersion`.
- `POST /user/email` & `POST /user/verify-email` — Sends and verifies registration OTPs.

## 3. Data Flow
1. `JWTFilter` validates incoming Bearer tokens via `JsonWebTokenService` and loads `UserPrincipal` through `MyUserDetailsService`.
2. `AuthController` applies `RateLimiterService` and delegates to `AuthService` or `OtpService`.
3. `AuthService` synchronizes password changes across `Users`, `Customer`, and `Staff` records.

## 4. Business Rules & Edge Cases
- **Token Revocation:** Password changes and resets increment `Users.tokenVersion`, invalidating all prior JWTs (`tv` claim mismatch).
- **Rate Limiting:** Login attempts are capped at 5 per 15 minutes; OTP dispatches are capped at 3 per 10 minutes.
- **Anti-Enumeration:** `/user/forgot-pass-email` always returns a generic `200 OK` message regardless of whether the email exists.
