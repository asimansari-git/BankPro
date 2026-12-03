# Account Feature

## 1. Purpose
Manages bank account lifecycle (`Account`), debit card issuance (`DebitCard`), balance inquiries, and pessimistic locking for financial transactions.

## 2. Endpoints / Entrypoints
- `POST /user/open-account` — Opens a `SAVING` or `CURRENT` account for the owning customer.
- `GET /user/check-balance?accountNumber=...` — Returns current balance for the owning customer.
- `POST /staff/add-one-account` — Staff-initiated account creation with optional initial balance.
- `GET /staff/get-account/{id}` — Read-only single account lookup.
- `GET /staff/get-all-accounts` — Paginated list of `AccountResponse` records.

## 3. Data Flow
1. `AccountController` enforces ownership (`@securityService`) on `/user/*` routes and delegates to `AccountService`.
2. `AccountService.openAccount` acquires a `PESSIMISTIC_WRITE` lock on `Customer`, issues a `DebitCard` with BCrypt-hashed 4-digit PIN and `SecureRandom` CVV, persists `Account`, and dispatches a confirmation email.

## 4. Business Rules & Edge Cases
- **Account Limits:** Customers may hold at most 2 accounts and at most 1 account per `AccountType` (`SAVING` / `CURRENT`).
- **Concurrency:** `Account` uses `@Version` optimistic locking plus `PESSIMISTIC_WRITE` (`findByAccountNumberWithLock`) for balance mutations.
- **Active Guard:** `requireActive` blocks mutations on non-`ACTIVE` accounts.
