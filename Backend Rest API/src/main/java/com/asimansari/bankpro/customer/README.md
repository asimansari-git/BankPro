# Customer Feature

## 1. Purpose
Manages customer profiles, staff-initiated customer creation, KYC-approved customer registration, and user dashboard lookups.

## 2. Endpoints / Entrypoints
- `GET /user/dashboard?id=...` — Returns `CustomerResponse` with accounts/cards for the authenticated owner (`@securityService.ownsCustomerId`).
- `POST /staff/add-one-customer` — Creates a customer directly, registers credentials, and sends welcome email.
- `GET /staff/get-customer?id=...` — Fetches a single `CustomerResponse` for staff.
- `GET /staff/get-all-customers` — Returns paginated `CustomerDetails` projections.

## 3. Data Flow
1. `CustomerController` delegates to `CustomerService`.
2. `CustomerService` persists `Customer` via `CustomerRepository` and registers `Users` credentials via `AuthService` (staff flow) or `UsersRepository` (pre-hashed application flow).
3. `findWithAccountsByCustomerID` uses an `@EntityGraph` to load accounts and cards without N+1 queries; `findCustomerDetailsPage` projects directly to `CustomerDetails`.

## 4. Business Rules & Edge Cases
- **Unique Email:** `addCustomer` and `registerCustomer` reject duplicate emails (`409 Conflict` via `IllegalStateException`).
- **Owner Authorization:** `/user/dashboard` enforces SpEL ownership matching the JWT subject (`customerID`).
