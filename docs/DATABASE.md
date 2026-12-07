# QuickCash Database Architecture & Documentation

## 1. Overview

The QuickCash backend uses **MySQL 8.0+** (`InnoDB`, `utf8mb4_unicode_ci`) with **Spring Data JPA / Hibernate** (`com.quickcash.entity.*`).

- **Primary Database**: `quickcash_db`
- **Integration Test Database**: `quickcash_test_db`
- **Total Core Tables**: `20`
- **SQL Scripts Location**: [database/](../database/)
  - [schema.sql](../database/schema.sql) — Full DDL for all 20 tables, constraints, and entity-level indexes
  - [indexes.sql](../database/indexes.sql) — Idempotent query-optimized performance indexes
  - [seed_data.sql](../database/seed_data.sql) — Sample development/demo dataset
  - [views_and_reports.sql](../database/views_and_reports.sql) — Operational reporting views
  - [verify_schema.sql](../database/verify_schema.sql) — Schema & invariant verification queries

---

## 2. Entity-Relationship Diagram (ERD)

```mermaid
erDiagram
    users ||--o| borrowers : "has profile"
    users ||--o| borrower_notification_preferences : "configures"
    users ||--o{ borrower_complaints : "files"
    users ||--o{ loans : "reviews (reviewed_by)"
    users ||--o{ loans : "collects (assigned_collector_id)"
    users ||--o{ disbursements : "confirms (confirmed_by)"
    users ||--o{ payments : "records (collector_id)"
    users ||--o{ reconciliations : "reconciles (reconciled_by)"
    users ||--o{ loan_follow_ups : "logs (collector_user_id)"
    users ||--o{ notifications : "receives (recipient_user_id)"

    borrowers ||--o{ loans : "applies for"
    borrower_complaints ||--o{ borrower_complaint_evidence : "attaches"

    loans ||--o| guarantors : "secured by"
    loans ||--o{ loan_installments : "scheduled into"
    loans ||--o| disbursements : "disbursed via"
    loans ||--o{ payments : "repaid by"
    loans ||--o{ loan_follow_ups : "tracked by"

    payments ||--o| receipts : "issues"
    payments ||--o| sms_notifications : "queues SMS"

    loan_installments ||--o{ installment_reminder_logs : "logs reminders"

    users {
        bigint user_id PK
        varchar email UK
        varchar phone UK
        varchar role
        varchar status
    }

    borrowers {
        bigint borrower_id PK
        bigint user_id FK
        varchar borrower_code UK
        varchar nic UK
        varchar status
    }

    loans {
        bigint loan_id PK
        varchar loan_code UK
        bigint borrower_id FK
        bigint reviewed_by FK
        bigint assigned_collector_id FK
        decimal outstanding_balance
        varchar status
        varchar repayment_plan_type
    }

    guarantors {
        bigint guarantor_id PK
        bigint loan_id FK
        varchar nic
        varchar phone
    }

    loan_installments {
        bigint installment_id PK
        bigint loan_id FK
        int installment_number
        date due_date
        decimal principal_due
        decimal interest_due
        decimal paid_amount
    }

    disbursements {
        bigint disbursement_id PK
        bigint loan_id FK
        bigint confirmed_by FK
        decimal amount
        varchar status
    }

    payments {
        bigint payment_id PK
        varchar payment_code UK
        varchar client_transaction_id UK
        bigint loan_id FK
        bigint collector_id FK
        decimal amount
        varchar status
        varchar source
    }

    receipts {
        bigint receipt_id PK
        varchar receipt_number UK
        bigint payment_id FK
    }

    reconciliations {
        bigint reconciliation_id PK
        date reconciliation_date UK
        bigint reconciled_by FK
        decimal system_collection_total
        decimal actual_amount
        decimal difference
        varchar status
    }

    loan_follow_ups {
        bigint note_id PK
        bigint loan_id FK
        bigint collector_user_id FK
        varchar outcome
        date next_follow_up_date
    }

    audit_logs {
        bigint audit_id PK
        bigint actor_user_id
        varchar action
        varchar entity_type
        bigint entity_id
    }

    notifications {
        bigint notification_id PK
        bigint recipient_user_id FK
        varchar type
        datetime read_at
    }

    sms_notifications {
        bigint sms_id PK
        bigint payment_id FK
        varchar status
        int attempt_count
    }

    installment_reminder_logs {
        bigint reminder_id PK
        bigint installment_id FK
        varchar reminder_type
        datetime sent_at
    }

    borrower_complaints {
        bigint complaint_id PK
        bigint user_id FK
        varchar category
        varchar status
    }

    borrower_complaint_evidence {
        bigint evidence_id PK
        bigint complaint_id FK
        varchar file_name
        longblob data
    }

    borrower_notification_preferences {
        bigint id PK
        bigint user_id FK
        boolean loan_updates
        boolean sms_alerts
    }

    staff_applications {
        bigint id PK
        varchar email UK
        varchar nic UK
        varchar requested_role
        varchar status
    }

    staff_complaints {
        bigint id PK
        bigint staff_user_id
        bigint complainant_user_id
        varchar status
    }

    staff_password_resets {
        bigint user_id PK
        varchar token_hash UK
        datetime expires_at
    }
```

---

## 3. Data Dictionary

### 3.1 `users`
Stores system accounts across all four roles (`BORROWER`, `COLLECTOR`, `MANAGER`, `OWNER`).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `user_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `full_name` | `VARCHAR(255)` | NO | — | User display name |
| `email` | `VARCHAR(255)` | NO | `UNIQUE` | Login email |
| `phone` | `VARCHAR(15)` | NO | `UNIQUE` | Contact / SMS phone |
| `password` | `VARCHAR(255)` | NO | — | BCrypt password hash |
| `role` | `VARCHAR(30)` | NO | `CHECK` | `Role` enum |
| `status` | `VARCHAR(30)` | NO | `DEFAULT 'PENDING'` | `UserStatus` enum |
| `auth_version` | `INT` | YES | `DEFAULT 0` | JWT invalidation counter (`NULL` = `0`) |
| `created_at` | `DATETIME(6)` | NO | — | Immutable creation timestamp |
| `updated_at` | `DATETIME(6)` | YES | — | Last update timestamp |

### 3.2 `borrowers`
Stores KYC profile details linked `1:1` with a `users` record.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `borrower_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `user_id` | `BIGINT` | NO | `UNIQUE`, `FK -> users(user_id)` | Owner user account |
| `borrower_code` | `VARCHAR(20)` | NO | `UNIQUE` | Business code (e.g., `BR-...`) |
| `nic` | `VARCHAR(12)` | NO | `UNIQUE` | Sri Lankan National ID |
| `address` | `VARCHAR(255)` | NO | — | Residential address |
| `date_of_birth` | `DATE` | YES | — | Optional DOB |
| `gender` | `VARCHAR(20)` | YES | — | Optional gender |
| `occupation` | `VARCHAR(255)` | YES | — | Borrower occupation |
| `monthly_income` | `DECIMAL(12,2)` | YES | `CHECK >= 0` | Declared monthly income |
| `status` | `VARCHAR(30)` | NO | `DEFAULT 'PENDING'` | `BorrowerStatus` enum |
| `created_at` | `DATETIME(6)` | NO | — | Creation timestamp |
| `updated_at` | `DATETIME(6)` | YES | — | Update timestamp |

### 3.3 `loans`
Tracks loan applications, approvals, collector assignments, repayment terms, and remaining balances.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `loan_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `loan_code` | `VARCHAR(30)` | NO | `UNIQUE` | Business loan code (`LN-...`) |
| `borrower_id` | `BIGINT` | NO | `FK -> borrowers(borrower_id)` | Applicant borrower |
| `requested_amount` | `DECIMAL(12,2)` | NO | `CHECK > 0` | Requested principal |
| `approved_amount` | `DECIMAL(12,2)` | YES | `CHECK > 0` | Approved principal |
| `purpose` | `VARCHAR(500)` | NO | — | Purpose of loan |
| `repayment_months` | `INT` | NO | `CHECK > 0` | Duration in months |
| `interest_rate` | `DECIMAL(5,2)` | YES | — | Interest percentage |
| `outstanding_balance` | `DECIMAL(12,2)` | YES | `CHECK >= 0` | Current unpaid balance |
| `status` | `VARCHAR(30)` | NO | `DEFAULT 'PENDING'` | `LoanStatus` enum |
| `application_date` | `DATETIME(6)` | NO | — | Submission timestamp |
| `reviewed_at` | `DATETIME(6)` | YES | — | Approval/rejection time |
| `reviewed_by` | `BIGINT` | YES | `FK -> users(user_id)` | Reviewing manager |
| `assigned_collector_id` | `BIGINT` | YES | `FK -> users(user_id)` | Assigned collector |
| `rejection_reason` | `VARCHAR(500)` | YES | — | Reason when rejected |
| `repayment_plan_type` | `VARCHAR(30)` | NO | `DEFAULT 'MONTHLY_PRINCIPAL_ONLY'` | Repayment method identifier |
| `total_repayment_amount` | `DECIMAL(12,2)` | YES | — | Principal + total interest |
| `interest_amount` | `DECIMAL(12,2)` | YES | — | Total calculated interest |
| `repayment_days` | `INT` | YES | — | Number of daily installments (if daily plan) |
| `preferred_repayment_plan_type` | `VARCHAR(30)` | YES | — | Borrower requested repayment preference |
| `preferred_repayment_days` | `INT` | YES | — | Borrower requested daily term |
| `borrower_terms_decision` | `VARCHAR(20)` | YES | — | Borrower terms decision |
| `terms_accepted_hash` | `VARCHAR(64)` | YES | — | SHA-256 acceptance hash |
| `terms_accepted_at` | `DATETIME(6)` | YES | — | Terms accepted timestamp |
| `terms_declined_at` | `DATETIME(6)` | YES | — | Terms declined timestamp |
| `terms_decline_reason` | `VARCHAR(500)` | YES | — | Reason for declining terms |
| `cancellation_reason` | `VARCHAR(500)` | YES | — | Borrower cancellation reason |
| `cancelled_at` | `DATETIME(6)` | YES | — | Cancellation timestamp |

### 3.4 `guarantors`
Stores the guarantor (`1:1` per loan) for loan applications.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `guarantor_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `loan_id` | `BIGINT` | NO | `UNIQUE`, `FK -> loans(loan_id)` | Associated loan |
| `full_name` | `VARCHAR(255)` | NO | — | Guarantor name |
| `nic` | `VARCHAR(12)` | NO | — | Guarantor NIC |
| `phone` | `VARCHAR(15)` | NO | — | Guarantor phone |
| `address` | `VARCHAR(255)` | NO | — | Guarantor address |
| `occupation` | `VARCHAR(255)` | YES | — | Guarantor occupation |

### 3.5 `loan_installments`
Amortized schedule rows per loan (`uk_loan_installment_number` enforces unique `(loan_id, installment_number)`).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `installment_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `loan_id` | `BIGINT` | NO | `FK -> loans(loan_id)` | Parent loan |
| `installment_number` | `INT` | NO | `UNIQUE(loan_id, installment_number)` | 1-based sequence |
| `due_date` | `DATE` | NO | — | Scheduled due date |
| `principal_due` | `DECIMAL(15,2)` | NO | `CHECK >= 0` | Principal component |
| `interest_due` | `DECIMAL(15,2)` | NO | `DEFAULT 0.00` | Interest component |
| `paid_amount` | `DECIMAL(15,2)` | NO | `DEFAULT 0.00` | Amount allocated so far |

### 3.6 `disbursements`
Tracks OTP-secured cash disbursement (`1:1` per loan).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `disbursement_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `loan_id` | `BIGINT` | NO | `UNIQUE`, `FK -> loans(loan_id)` | Disbursed loan |
| `amount` | `DECIMAL(12,2)` | NO | `CHECK > 0` | Disbursed amount |
| `otp_hash` | `VARCHAR(255)` | NO | — | Hashed OTP |
| `otp_attempts` | `INT` | NO | `DEFAULT 0` | Failed/verified attempts |
| `otp_expires_at` | `DATETIME(6)` | NO | — | Expiration timestamp |
| `otp_verified_at` | `DATETIME(6)` | YES | — | OTP verification time |
| `disbursed_at` | `DATETIME(6)` | YES | — | Completion time |
| `confirmed_by` | `BIGINT` | YES | `FK -> users(user_id)` | Confirming staff user |
| `status` | `VARCHAR(30)` | NO | `CHECK` | `DisbursementStatus` enum |
| `created_at` | `DATETIME(6)` | NO | — | Record creation time |

### 3.7 `payments`
Immutable-style ledger of collector repayments with `client_transaction_id` for offline/online idempotency.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `payment_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `payment_code` | `VARCHAR(30)` | NO | `UNIQUE` | Business code (`PAY-...`) |
| `client_transaction_id` | `VARCHAR(100)` | NO | `UNIQUE (uk_payment_client_transaction)` | Idempotency key |
| `loan_id` | `BIGINT` | NO | `FK -> loans(loan_id)` | Target loan |
| `collector_id` | `BIGINT` | NO | `FK -> users(user_id)` | Recording collector |
| `amount` | `DECIMAL(12,2)` | NO | `CHECK > 0` | Paid amount |
| `balance_before` | `DECIMAL(12,2)` | NO | `CHECK >= 0` | Loan balance before payment |
| `balance_after` | `DECIMAL(12,2)` | NO | `CHECK >= 0` | Loan balance after payment |
| `status` | `VARCHAR(30)` | NO | `CHECK` | `PaymentStatus` enum |
| `source` | `VARCHAR(30)` | NO | `CHECK` | `PaymentSource` enum |
| `payment_date` | `DATETIME(6)` | NO | — | Effective payment time |
| `created_at` | `DATETIME(6)` | NO | — | Persistence time |

### 3.8 `receipts`
Issued `1:1` for each accepted payment (`uk_receipt_number`, `uk_receipt_payment`).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `receipt_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `receipt_number` | `VARCHAR(40)` | NO | `UNIQUE (uk_receipt_number)` | Receipt number (`RCP-...`) |
| `payment_id` | `BIGINT` | NO | `UNIQUE`, `FK -> payments(payment_id)` | Linked payment |
| `issued_at` | `DATETIME(6)` | NO | — | Issue timestamp |

### 3.9 `reconciliations`
Daily cash-to-system reconciliation records (`uk_reconciliation_date` enforces one entry per calendar date).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `reconciliation_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `reconciliation_date` | `DATE` | NO | `UNIQUE (uk_reconciliation_date)` | Reconciled business day |
| `system_collection_total` | `DECIMAL(12,2)` | NO | — | Sum of accepted payments |
| `actual_amount` | `DECIMAL(12,2)` | NO | — | Counted physical/bank cash |
| `difference` | `DECIMAL(12,2)` | NO | — | Variance (`actual - system`) |
| `status` | `VARCHAR(30)` | NO | `CHECK` | `ReconciliationStatus` enum |
| `note` | `VARCHAR(500)` | YES | — | Manager notes |
| `reconciled_by` | `BIGINT` | NO | `FK -> users(user_id)` | Reconciling manager |
| `reconciled_at` | `DATETIME(6)` | NO | — | Reconciliation timestamp |

### 3.10 `loan_follow_ups`
Collector follow-up notes and promised payment dates (`idx_followup_loan_created`).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `note_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `loan_id` | `BIGINT` | NO | `FK -> loans(loan_id)` | Target loan |
| `collector_user_id` | `BIGINT` | NO | `FK -> users(user_id)` | Collector logging note |
| `outcome` | `VARCHAR(30)` | NO | `CHECK` | `FollowUpOutcome` enum |
| `note` | `VARCHAR(500)` | NO | — | Follow-up summary |
| `next_follow_up_date` | `DATE` | YES | — | Scheduled next action |
| `created_at` | `DATETIME(6)` | NO | — | Created timestamp (`Asia/Colombo`) |

### 3.11 `audit_logs`
System-wide audit trail indexed by `(entity_type, entity_id)` and `created_at`.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `audit_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `actor_user_id` | `BIGINT` | YES | — | Acting user ID |
| `actor_email` | `VARCHAR(150)` | YES | — | Acting user email snapshot |
| `actor_role` | `VARCHAR(30)` | YES | — | Acting role snapshot |
| `action` | `VARCHAR(60)` | NO | `CHECK` | `AuditAction` enum |
| `entity_type` | `VARCHAR(50)` | NO | `idx_audit_entity` | Target entity class/name |
| `entity_id` | `BIGINT` | NO | `idx_audit_entity` | Target entity primary key |
| `reference_code` | `VARCHAR(100)` | YES | — | Business code snapshot |
| `description` | `VARCHAR(1000)` | YES | — | Human-readable detail |
| `created_at` | `DATETIME(6)` | NO | `idx_audit_created_at` | Event timestamp |

### 3.12 `notifications`
In-app user notifications indexed by `recipient_user_id` and `created_at`.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `notification_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `recipient_user_id` | `BIGINT` | NO | `FK -> users(user_id)` | Recipient user |
| `type` | `VARCHAR(50)` | NO | `CHECK` | `NotificationType` enum |
| `title` | `VARCHAR(150)` | NO | — | Notification title |
| `message` | `VARCHAR(1000)` | NO | — | Notification body |
| `created_at` | `DATETIME(6)` | NO | `idx_notification_created` | Created timestamp |
| `read_at` | `DATETIME(6)` | YES | — | Read timestamp (`NULL` = unread) |

### 3.13 `sms_notifications`
Transactional SMS outbox table (`1:1` per payment via `uk_sms_payment`) supporting atomic claim-and-dispatch.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `sms_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `payment_id` | `BIGINT` | NO | `UNIQUE`, `FK -> payments(payment_id)` | Triggering payment |
| `recipient_phone` | `VARCHAR(20)` | NO | — | Target phone number |
| `message_body` | `VARCHAR(1000)` | NO | — | SMS text |
| `status` | `VARCHAR(20)` | NO | `DEFAULT 'PENDING'` | `SmsNotificationStatus` enum |
| `attempt_count` | `INT` | NO | `DEFAULT 0` | Delivery attempt counter |
| `last_error` | `VARCHAR(500)` | YES | — | Last gateway error |
| `created_at` | `DATETIME(6)` | NO | — | Queued timestamp |
| `processing_started_at` | `DATETIME(6)` | YES | — | Worker claim timestamp |
| `sent_at` | `DATETIME(6)` | YES | — | Delivery timestamp |

### 3.14 `installment_reminder_logs`
Deduplication log preventing duplicate due/overdue reminders (`uk_installment_reminder`).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `reminder_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `installment_id` | `BIGINT` | NO | `FK -> loan_installments(installment_id)` | Target installment |
| `reminder_type` | `VARCHAR(50)` | NO | `UNIQUE(installment_id, reminder_type)` | `NotificationType` enum |
| `sent_at` | `DATETIME(6)` | NO | — | Timestamp (`Asia/Colombo`) |

### 3.15 `borrower_complaints`
Borrower support complaints filed against loans/collections (`idx_borrower_complaints_user`).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `complaint_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `user_id` | `BIGINT` | NO | `FK -> users(user_id)` | Filing borrower user |
| `category` | `VARCHAR(40)` | NO | — | Complaint category |
| `subject` | `VARCHAR(150)` | NO | — | Complaint subject |
| `description` | `VARCHAR(5000)` | NO | — | Complaint description |
| `status` | `VARCHAR(25)` | NO | `DEFAULT 'OPEN'` | Complaint workflow status |
| `owner_response` | `VARCHAR(5000)` | YES | — | Owner/admin response |
| `created_at` | `DATETIME(6)` | NO | — | Creation timestamp |

### 3.16 `borrower_complaint_evidence`
Binary file attachments linked to `borrower_complaints`.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `evidence_id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `complaint_id` | `BIGINT` | NO | `FK -> borrower_complaints(complaint_id)` | Parent complaint |
| `file_name` | `VARCHAR(180)` | NO | — | Uploaded file name |
| `content_type` | `VARCHAR(40)` | NO | — | MIME type |
| `size` | `BIGINT` | NO | `CHECK >= 0` | File size in bytes |
| `data` | `LONGBLOB` | NO | — | Binary attachment bytes |

### 3.17 `borrower_notification_preferences`
Per-borrower notification opt-in/opt-out settings (`1:1` with `users`).

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `user_id` | `BIGINT` | NO | `UNIQUE`, `FK -> users(user_id)` | Borrower user |
| `loan_updates` | `BOOLEAN` | NO | `DEFAULT TRUE` | Loan status alerts |
| `payment_reminders` | `BOOLEAN` | NO | `DEFAULT TRUE` | Due reminder alerts |
| `payment_notifications` | `BOOLEAN` | NO | `DEFAULT TRUE` | Payment receipt alerts |
| `sms_alerts` | `BOOLEAN` | NO | `DEFAULT FALSE` | SMS alert opt-in |
| `updated_at` | `DATETIME(6)` | YES | — | Last preference update |

### 3.18 `staff_applications`
Manager and collector onboarding applications reviewed by the owner.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `full_name` | `VARCHAR(100)` | NO | — | Applicant full name |
| `email` | `VARCHAR(255)` | NO | `UNIQUE` | Applicant email |
| `phone` | `VARCHAR(15)` | NO | `UNIQUE` | Applicant phone |
| `nic` | `VARCHAR(12)` | NO | `UNIQUE` | Applicant NIC |
| `requested_role` | `VARCHAR(30)` | NO | `CHECK` | `Role` enum |
| `password_hash` | `VARCHAR(100)` | YES | — | Pre-hashed password |
| `status` | `VARCHAR(30)` | NO | `DEFAULT 'PENDING'` | `StaffApplication.Status` |
| `submitted_at` | `DATETIME(6)` | NO | — | Submission instant |
| `reviewed_at` | `DATETIME(6)` | YES | — | Review instant |
| `reviewer_id` | `BIGINT` | YES | — | Reviewing owner ID |
| `reason` | `VARCHAR(500)` | YES | — | Rejection/review reason |
| `approved_user_id` | `BIGINT` | YES | — | Created `users.user_id` |

### 3.19 `staff_complaints`
Complaints raised against staff members and reviewed by the owner.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | NO | `PK`, `AUTO_INCREMENT` | Primary identifier |
| `staff_user_id` | `BIGINT` | NO | — | Reported staff user ID |
| `complainant_user_id` | `BIGINT` | NO | — | Reporting user ID |
| `category` | `VARCHAR(100)` | NO | — | Complaint category |
| `description` | `VARCHAR(2000)` | NO | — | Complaint details |
| `evidence_reference` | `VARCHAR(500)` | YES | — | Optional reference |
| `status` | `VARCHAR(30)` | NO | `DEFAULT 'OPEN'` | `StaffComplaint.Status` |
| `created_at` | `DATETIME(6)` | NO | — | Creation instant |
| `reviewed_at` | `DATETIME(6)` | YES | — | Review instant |
| `reviewer_id` | `BIGINT` | YES | — | Reviewing owner ID |
| `review_notes` | `VARCHAR(1000)` | YES | — | Resolution notes |

### 3.20 `staff_password_resets`
One-time hashed reset tokens issued for staff password resets.

| Column | Type | Null | Key / Constraint | Notes |
| --- | --- | --- | --- | --- |
| `user_id` | `BIGINT` | NO | `PK` | Target staff `users.user_id` |
| `token_hash` | `VARCHAR(64)` | NO | `UNIQUE` | SHA-256 token hash |
| `expires_at` | `DATETIME(6)` | NO | — | Token expiration instant |

---

## 4. Enumerated Values

- **`Role`**: `BORROWER`, `MANAGER`, `COLLECTOR`, `OWNER`
- **`UserStatus`**: `PENDING`, `ACTIVE`, `REJECTED`, `SUSPENDED`
- **`BorrowerStatus`**: `PENDING`, `APPROVED`, `REJECTED`
- **`LoanStatus`**: `PENDING`, `APPROVED`, `REJECTED`, `ACTIVE`, `COMPLETED`, `CANCELLED`
- **`DisbursementStatus`**: `OTP_PENDING`, `COMPLETED`, `EXPIRED`
- **`PaymentStatus`**: `ACCEPTED`, `REVERSED`
- **`PaymentSource`**: `ONLINE`, `OFFLINE_SYNC`
- **`ReconciliationStatus`**: `MATCHED`, `MISMATCH`
- **`FollowUpOutcome`**: `CONTACTED`, `PROMISED_TO_PAY`, `NO_ANSWER`, `NOT_HOME`, `OTHER`
- **`AuditAction`**: `BORROWER_APPROVED`, `BORROWER_REJECTED`, `LOAN_APPLICATION_CREATED`, `LOAN_APPROVED`, `LOAN_REJECTED`, `DISBURSEMENT_COMPLETED`, `PAYMENT_RECORDED`, `RECONCILIATION_CREATED`, `MANAGER_CREATED`, `MANAGER_ACTIVATED`, `MANAGER_DEACTIVATED`, `COLLECTOR_ASSIGNED`, `COLLECTOR_REASSIGNED`, `FOLLOW_UP_RECORDED`, `COLLECTOR_CREATED`, `COLLECTOR_ACTIVATED`, `COLLECTOR_DEACTIVATED`, `STAFF_APPLICATION_APPROVED`, `STAFF_APPLICATION_REJECTED`, `STAFF_COMPLAINT_CREATED`, `STAFF_COMPLAINT_REVIEWED`, `STAFF_RESET_INVITED`, `STAFF_PASSWORD_RESET`, `BORROWER_TERMS_ACCEPTED`, `BORROWER_TERMS_DECLINED`, `BORROWER_LOAN_CANCELLED`, `BORROWER_PROFILE_UPDATED`, `BORROWER_PASSWORD_CHANGED`, `BORROWER_NOTIFICATION_PREFERENCES_UPDATED`, `BORROWER_COMPLAINT_CREATED`, `BORROWER_COMPLAINT_EVIDENCE_ADDED`
- **`NotificationType`**: `LOAN_APPLICATION_SUBMITTED`, `LOAN_APPROVED`, `LOAN_REJECTED`, `PAYMENT_RECEIVED`, `PAYMENT_DUE_REMINDER`, `PAYMENT_OVERDUE`
- **`SmsNotificationStatus`**: `PENDING`, `PROCESSING`, `SENT`, `FAILED`
- **`StaffApplication.Status`**: `PENDING`, `APPROVED`, `REJECTED`
- **`StaffComplaint.Status`**: `OPEN`, `INVESTIGATING`, `RESOLVED`, `DISMISSED`

---

## 5. Concurrency, Locking & Idempotency Design

1. **Pessimistic Row Locking (`SELECT ... FOR UPDATE`)**:
   - `BorrowerRepository.findByIdForUpdate` / `findByUserIdForUpdate`
   - `LoanRepository.findByIdForUpdate`
   - `DisbursementRepository.findByIdForUpdate` / `findByLoanIdForUpdate`
   Prevents race conditions during concurrent loan approvals, OTP disbursement confirmations, and balance updates.
2. **Idempotent Offline/Online Payments**:
   - `payments.client_transaction_id` (`uk_payment_client_transaction`) guarantees duplicate mobile sync retries cannot double-post payments.
3. **Duplicate Reminder Prevention**:
   - `installment_reminder_logs` enforces `UNIQUE (installment_id, reminder_type)` so scheduled jobs cannot send duplicate reminders for the same installment state.
4. **Atomic SMS Outbox Processing**:
   - `SmsNotificationRepository.claimSms` transitions `PENDING -> PROCESSING` atomically with `processing_started_at`, while `markStuckProcessingForReview` recovers timed-out jobs.

---

## 6. MySQL Setup & Execution Commands

### Initialize Schema, Indexes, Views & Sample Seed Data
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/indexes.sql
mysql -u root -p < database/views_and_reports.sql
mysql -u root -p < database/seed_data.sql
```

### Verify Schema & Data Integrity
```bash
mysql -u root -p < database/verify_schema.sql
```

### Integration Test Database Setup
The database integration tests (`*DatabaseIntegrationTest.java`) expect a separate MySQL database named `quickcash_test_db` and the environment variables `DB_PASSWORD` and `QUICKCASH_DB_TESTS=true`:

```sql
CREATE DATABASE IF NOT EXISTS quickcash_test_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

```powershell
$env:DB_PASSWORD="your_mysql_password"
$env:QUICKCASH_DB_TESTS="true"
mvn test
```
