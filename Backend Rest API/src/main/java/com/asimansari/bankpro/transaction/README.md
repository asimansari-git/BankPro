# Transaction Feature

## 1. Purpose
Handles all financial ledger operations (deposits, withdrawals, account-to-account transfers, and paginated transaction history) for both customers and bank staff.

## 2. Endpoints / Entrypoints
- `PUT /user/withdraw` — PIN-verified withdrawal for owning customer.
- `POST /user/deposit` — PIN-verified deposit for owning customer.
- `PUT /user/transfer` — PIN-verified transfer from owning customer's account.
- `GET /user/transaction-history?accountNumber=...` — Paginated ledger history for owning customer.
- `POST /staff/deposit` & `PUT /staff/withdraw` — Staff-initiated balance adjustments.
- `PUT /staff/transfer-amount` — Staff-initiated transfer returning `TransactionResponse`.
- `GET /staff/all-transactions` — Paginated global ledger view for staff.

## 3. Data Flow
1. `TransactionController` enforces `@PreAuthorize` ownership and `RateLimiterService` (5 PIN attempts / 15 min) on `/user/*` mutations.
2. `TransactionService` verifies the BCrypt PIN *before* acquiring `PESSIMISTIC_WRITE` locks, locks transfer pairs in ascending `accountNumber` order to prevent deadlocks, validates `Status.ACTIVE` via `AccountService.requireActive`, updates balances with `BigDecimal` (`scale=4`, `HALF_EVEN`), and persists `Transaction` records.

## 4. Business Rules & Edge Cases
- **Minimum Balance:** Withdrawals and transfers must leave at least `100` in the source account.
- **Self-Transfer Guard:** `TransferDTO` rejects `accountIdOfSender.equals(accountIdOfReceiver)`.
- **Deadlock Prevention:** `lockOrderedPair` always acquires the lower account number lock first.
