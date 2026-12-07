# BankPro — Bank Account Management System

## Project Overview

BankPro is a full-stack banking application designed to streamline core banking operations for admins, staff, and customers. The **backend REST API is complete**, built with **Java 25** and **Spring Boot 4.1.1** using a feature-first modular architecture, stateless JWT authentication with token-version revocation, pessimistic and optimistic database locking for concurrency safety, Flyway schema migrations, RFC 7807 `ProblemDetail` error handling, OpenAPI/Swagger documentation, and Prometheus/Actuator observability.

- **Frontend (Live):** [Netlify](https://resonant-caramel-052c2b.netlify.app)
- **Backend (Live):** [Render](https://bankpro.onrender.com)
- **API Javadoc:** [Documentation/index.html](Documentation/index.html)

---

## Tech Stack & Architecture

- **Backend:** Java 25 (Virtual Threads enabled), Spring Boot 4.1.1, Spring Web MVC, Spring Data JPA, Spring Security, Spring Validation, Spring Mail
- **Database & Migrations:** PostgreSQL, Flyway (`V1__init_schema.sql`, `V2__add_token_version.sql`, `V3__add_fk_indexes.sql`), `BigDecimal` monetary arithmetic, `@Lock(LockModeType.PESSIMISTIC_WRITE)` with deterministic lock ordering, and `@Version` optimistic locking
- **Security:** Stateless JWT (`jjwt`), `tokenVersion` revocation on password change, method-level `@PreAuthorize` ownership checks (`SecurityService`), BCrypt password hashing, rate limiting (`429 Too Many Requests`), and security response headers (CSP, HSTS)
- **API & Observability:** `springdoc-openapi-starter-webmvc-ui` (`/swagger-ui/index.html`, `/v3/api-docs`), RFC 7807 `ProblemDetail` via `@RestControllerAdvice`, Spring Boot Actuator (`/actuator/health/**`, `metrics`, `prometheus`)
- **Testing & CI:** JUnit 5, Mockito, `@WebMvcTest` security slices, Testcontainers PostgreSQL concurrency/migration integration tests, multi-stage non-root `Dockerfile`, and GitHub Actions (`.github/workflows/ci.yml`)

### Repository Structure

- `Backend Rest API/` — Spring Boot backend (`com.asimansari.bankpro`: `account`, `application`, `auth`, `customer`, `notification`, `staff`, `transaction`, `config`, `shared`)
- `Front-end/` — Static HTML/CSS/JS client interface
- `Documentation/` — Generated Javadoc HTML for `com.asimansari.bankpro`
- `docs/adr/` — Architecture Decision Records (`001-feature-first-structure.md`)
- `Data-Volume/` — Optional PostgreSQL sample dump (`db_backup.dump`)

---

## Features

### Admin
- Full administrative access, including registering staff and admin accounts and managing system operations.

### Staff
- Reviews and approves or rejects customer registration applications.
- Manages customer onboarding, deposits, withdrawals, transfers, and account creation.
- Views paginated account, customer, and transaction records.

### User (Customer)
- Registers via email OTP verification, logs in with JWT authentication, and opens bank accounts.
- Transfers funds between active accounts, deposits/withdraws with PIN verification, and views account balances and transaction history.
- Changes password (automatically revoking prior JWTs via `tokenVersion`) or resets a forgotten password via OTP.

### Public Endpoints
- Login (`/auth/login` / `/login`)
- Email verification & OTP validation
- Customer application / registration form
- Forgot password & OTP reset
- OpenAPI UI (`/swagger-ui/index.html`, `/v3/api-docs`) and Actuator health probes (`/actuator/health/**`)

### Registration Workflow
1. User provides a valid email address and requests an OTP.
2. User verifies the OTP and submits the registration/application form with a password.
3. User receives an email confirming the application is under review.
4. Staff reviews and approves or rejects the application.
5. Upon approval, the user receives their customer ID by email, logs in, and opens an account (with initial deposits facilitated by staff).

---

## How to Run the Project

### Prerequisites
- **JDK 25** (for local backend runs or builds)
- **PostgreSQL** (or Docker for Testcontainers / containerized deployment)
- **Docker** *(optional, for container builds)*

### Database Setup
Create an empty PostgreSQL database. Flyway automatically applies all schema migrations on startup (`ddl-auto: validate` by default):

```sql
CREATE DATABASE bankpro;
```

*(Optional)* To restore sample data from `Data-Volume/db_backup.dump`:

```bash
pg_restore -U <username> -d <database_name> -h <hostname> -p <port> -W ./Data-Volume/db_backup.dump
```

### Environment Variables

| Variable | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `DATASOURCE_URL` | Yes | — | JDBC URL (e.g. `jdbc:postgresql://localhost:5432/bankpro`) |
| `DATASOURCE_USERNAME` | Yes | — | PostgreSQL username |
| `DATASOURCE_PASSWORD` | Yes | — | PostgreSQL password |
| `SECRET_KEY` | Yes | — | 256-bit (≥32-char) JWT signing secret |
| `ADMIN_PASSWORD` | Yes | — | Initial admin password (minimum 12 characters) |
| `ADMIN_USERNAME` | No | `admin` | Initial admin username |
| `JWT_EXPIRY_DURATION` | No | `1800000` | JWT lifetime in milliseconds (30 minutes) |
| `MY_EMAIL` | Yes | — | SMTP sender email address |
| `MY_EMAIL_APP_PASS` | Yes | — | SMTP email password or app password |
| `MAIL_HOST` | Yes | — | SMTP host (e.g. `smtp.gmail.com`) |
| `MAIL_PORT` | Yes | — | SMTP port (e.g. `587`) |
| `FRONTEND_URL` | Yes | — | Allowed CORS origin (e.g. `http://127.0.0.1:5500`) |
| `JPA_DDL_AUTO` | No | `validate` | Hibernate DDL mode |
| `JPA_SHOW_SQL` | No | `false` | Log formatted SQL queries |

### Running the Backend

**Using Maven Wrapper:**
```bash
cd "Backend Rest API"
./mvnw spring-boot:run
```

**Using Docker:**
```bash
docker build -t bankpro "Backend Rest API"
docker run -p 8080:8080 --env-file .env bankpro
```

Once running, interactive API documentation is available at `http://localhost:8080/swagger-ui/index.html` and health probes at `http://localhost:8080/actuator/health`.

### Running Tests

```bash
cd "Backend Rest API"
./mvnw test
```

Unit tests and `@WebMvcTest` security slice tests run without external dependencies. `BankProPostgresIntegrationTest` (Flyway validation + multi-threaded concurrency tests) runs automatically when Docker is available.

### Frontend Setup
1. Open `Front-end/index.html` in VS Code.
2. Serve it using the [Live Server](https://marketplace.visualstudio.com/items?itemName=ritwickdey.LiveServer) extension (default `http://127.0.0.1:5500`).

---

## Regenerating Javadoc

To regenerate the static Javadoc site in `Documentation/` from `Backend Rest API/src/main/java`:

```bash
cd "Backend Rest API" && ./mvnw dependency:build-classpath -o -Dmdep.outputFile=/tmp/cp.txt && cd ..
rm -rf Documentation/*
javadoc -d Documentation \
  -sourcepath "Backend Rest API/src/main/java" \
  -subpackages com.asimansari.bankpro \
  -cp "$(cat /tmp/cp.txt)" \
  -encoding UTF-8 -charset UTF-8 \
  -splitindex -use -author -version \
  -windowtitle "BankPro API Documentation" \
  -doctitle "BankPro Backend REST API (v1.0.3)"
```

---

## Contributions

Contributions, issues, and suggestions are welcome. Feel free to open an issue or submit a pull request.
