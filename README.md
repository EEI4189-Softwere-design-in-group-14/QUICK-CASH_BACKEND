# QuickCash Backend

Spring Boot REST API backend for the **QuickCash** micro-lending and field-collection platform, built with Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA / Hibernate, and MySQL 8.

## Tech Stack

- **Runtime**: Java 21, Maven
- **Framework**: Spring Boot 4.1.1 (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`)
- **Database**: MySQL 8 (`mysql-connector-j`)
- **Auth**: JWT (`io.jsonwebtoken:jjwt` 0.13.0)
- **PDF Receipts**: OpenPDF (`com.github.librepdf:openpdf`)
- **SMS Gateways**: Configurable (`mock`, `notify`, `textbee`)

## Project Structure

- `src/main/java/com/quickcash/entity/` — 14 JPA entities & 12 domain enums
- `src/main/java/com/quickcash/repository/` — Spring Data JPA repositories & pessimistic lock queries
- `src/main/java/com/quickcash/service/` — Business logic, repayment scheduling, disbursement OTP, SMS outbox, reconciliation
- `src/main/java/com/quickcash/controller/` — Role-secured REST endpoints (`OWNER`, `MANAGER`, `COLLECTOR`, `BORROWER`)
- `database/` — MySQL 8 DDL schema, query indexes, operational views, seed data, and integrity verification scripts
- `docs/DATABASE.md` — Full Entity-Relationship Diagram (ERD), data dictionary, and DB design notes

## Database Setup

For full schema details, ER diagram, and data dictionary, see [docs/DATABASE.md](docs/DATABASE.md).

```bash
# 1. Create quickcash_db and all 14 tables
mysql -u root -p < database/schema.sql

# 2. Apply query-optimized composite indexes
mysql -u root -p < database/indexes.sql

# 3. Create operational reporting views
mysql -u root -p < database/views_and_reports.sql

# 4. (Optional) Load sample development seed data
mysql -u root -p < database/seed_data.sql

# 5. Verify schema and data invariants
mysql -u root -p < database/verify_schema.sql
```

## Configuration & Running Locally

Configure the required environment variables before starting the application:

| Variable | Description | Default |
| --- | --- | --- |
| `DB_PASSWORD` | MySQL password for `quickcash_db` | — |
| `JWT_SECRET` | Base64-encoded JWT signing secret | — |
| `SMS_PROVIDER` | SMS gateway (`mock`, `notify`, `textbee`) | `mock` |
| `SMS_DISPATCH_ENABLED` | Enable background SMS outbox worker | `false` |

Run unit tests:

```bash
mvn test
```

Run database integration tests (requires MySQL `quickcash_test_db`):

```powershell
$env:DB_PASSWORD="your_mysql_password"
$env:QUICKCASH_DB_TESTS="true"
mvn test
```
