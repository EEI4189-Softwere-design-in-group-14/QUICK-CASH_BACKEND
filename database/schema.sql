-- ============================================================================
-- QuickCash Backend - MySQL 8 Database Schema
-- ============================================================================
-- Matches the JPA/Hibernate entity definitions under com.quickcash.entity
-- Target RDBMS : MySQL 8.0+
-- Charset      : utf8mb4 / utf8mb4_unicode_ci
-- Engine       : InnoDB
-- ============================================================================

CREATE DATABASE IF NOT EXISTS quickcash_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE quickcash_db;

-- ----------------------------------------------------------------------------
-- 1. users
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    user_id     BIGINT       NOT NULL AUTO_INCREMENT,
    full_name   VARCHAR(255) NOT NULL,
    email       VARCHAR(255) NOT NULL,
    phone       VARCHAR(15)  NOT NULL,
    password    VARCHAR(255) NOT NULL,
    role        VARCHAR(30)  NOT NULL,
    status        VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    auth_version  INT          NULL     DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_users PRIMARY KEY (user_id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_phone UNIQUE (phone),
    CONSTRAINT chk_users_role CHECK (role IN ('BORROWER', 'MANAGER', 'COLLECTOR', 'OWNER')),
    CONSTRAINT chk_users_status CHECK (status IN ('PENDING', 'ACTIVE', 'REJECTED', 'SUSPENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 2. borrowers
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS borrowers (
    borrower_id     BIGINT        NOT NULL AUTO_INCREMENT,
    user_id         BIGINT        NOT NULL,
    borrower_code   VARCHAR(20)   NOT NULL,
    nic             VARCHAR(12)   NOT NULL,
    address         VARCHAR(255)  NOT NULL,
    date_of_birth   DATE          NULL,
    gender          VARCHAR(20)   NULL,
    occupation      VARCHAR(255)  NULL,
    monthly_income  DECIMAL(12,2) NULL,
    status          VARCHAR(30)   NOT NULL DEFAULT 'PENDING',
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_borrowers PRIMARY KEY (borrower_id),
    CONSTRAINT uk_borrowers_user_id UNIQUE (user_id),
    CONSTRAINT uk_borrowers_code UNIQUE (borrower_code),
    CONSTRAINT uk_borrowers_nic UNIQUE (nic),
    CONSTRAINT fk_borrowers_user FOREIGN KEY (user_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_borrowers_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_borrowers_monthly_income CHECK (monthly_income IS NULL OR monthly_income >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 3. loans
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS loans (
    loan_id                 BIGINT        NOT NULL AUTO_INCREMENT,
    loan_code               VARCHAR(30)   NOT NULL,
    borrower_id             BIGINT        NOT NULL,
    requested_amount        DECIMAL(12,2) NOT NULL,
    approved_amount         DECIMAL(12,2) NULL,
    purpose                 VARCHAR(500)  NOT NULL,
    repayment_months        INT           NOT NULL,
    interest_rate           DECIMAL(5,2)  NULL,
    outstanding_balance     DECIMAL(12,2) NULL,
    status                  VARCHAR(30)   NOT NULL DEFAULT 'PENDING',
    application_date        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at             DATETIME(6)   NULL,
    reviewed_by             BIGINT        NULL,
    assigned_collector_id   BIGINT        NULL,
    rejection_reason        VARCHAR(500)  NULL,
    repayment_plan_type     VARCHAR(30)   NOT NULL DEFAULT 'MONTHLY_PRINCIPAL_ONLY',
    total_repayment_amount        DECIMAL(12,2) NULL,
    interest_amount               DECIMAL(12,2) NULL,
    repayment_days                INT           NULL,
    preferred_repayment_plan_type VARCHAR(30)   NULL,
    preferred_repayment_days      INT           NULL,
    borrower_terms_decision       VARCHAR(20)   NULL,
    terms_accepted_hash           VARCHAR(64)   NULL,
    terms_accepted_at             DATETIME(6)   NULL,
    terms_declined_at             DATETIME(6)   NULL,
    terms_decline_reason          VARCHAR(500)  NULL,
    cancellation_reason           VARCHAR(500)  NULL,
    cancelled_at                  DATETIME(6)   NULL,
    CONSTRAINT pk_loans PRIMARY KEY (loan_id),
    CONSTRAINT uk_loans_code UNIQUE (loan_code),
    CONSTRAINT fk_loans_borrower FOREIGN KEY (borrower_id) REFERENCES borrowers (borrower_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_loans_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE SET NULL,
    CONSTRAINT fk_loans_collector FOREIGN KEY (assigned_collector_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE SET NULL,
    CONSTRAINT chk_loans_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'ACTIVE', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT chk_loans_requested_amount CHECK (requested_amount > 0),
    CONSTRAINT chk_loans_approved_amount CHECK (approved_amount IS NULL OR approved_amount > 0),
    CONSTRAINT chk_loans_repayment_months CHECK (repayment_months > 0),
    CONSTRAINT chk_loans_outstanding CHECK (outstanding_balance IS NULL OR outstanding_balance >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 4. guarantors
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS guarantors (
    guarantor_id  BIGINT       NOT NULL AUTO_INCREMENT,
    loan_id       BIGINT       NOT NULL,
    full_name     VARCHAR(255) NOT NULL,
    nic           VARCHAR(12)  NOT NULL,
    phone         VARCHAR(15)  NOT NULL,
    address       VARCHAR(255) NOT NULL,
    occupation    VARCHAR(255) NULL,
    CONSTRAINT pk_guarantors PRIMARY KEY (guarantor_id),
    CONSTRAINT uk_guarantors_loan_id UNIQUE (loan_id),
    CONSTRAINT fk_guarantors_loan FOREIGN KEY (loan_id) REFERENCES loans (loan_id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 5. loan_installments
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS loan_installments (
    installment_id      BIGINT        NOT NULL AUTO_INCREMENT,
    loan_id             BIGINT        NOT NULL,
    installment_number  INT           NOT NULL,
    due_date            DATE          NOT NULL,
    principal_due       DECIMAL(15,2) NOT NULL,
    interest_due        DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    paid_amount         DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    CONSTRAINT pk_loan_installments PRIMARY KEY (installment_id),
    CONSTRAINT uk_loan_installment_number UNIQUE (loan_id, installment_number),
    CONSTRAINT fk_installments_loan FOREIGN KEY (loan_id) REFERENCES loans (loan_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_installment_number CHECK (installment_number >= 1),
    CONSTRAINT chk_installment_principal CHECK (principal_due >= 0),
    CONSTRAINT chk_installment_interest CHECK (interest_due >= 0),
    CONSTRAINT chk_installment_paid CHECK (paid_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 6. disbursements
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS disbursements (
    disbursement_id  BIGINT        NOT NULL AUTO_INCREMENT,
    loan_id          BIGINT        NOT NULL,
    amount           DECIMAL(12,2) NOT NULL,
    otp_hash         VARCHAR(255)  NOT NULL,
    otp_attempts     INT           NOT NULL DEFAULT 0,
    otp_expires_at   DATETIME(6)   NOT NULL,
    otp_verified_at  DATETIME(6)   NULL,
    disbursed_at     DATETIME(6)   NULL,
    confirmed_by     BIGINT        NULL,
    status           VARCHAR(30)   NOT NULL,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_disbursements PRIMARY KEY (disbursement_id),
    CONSTRAINT uk_disbursements_loan_id UNIQUE (loan_id),
    CONSTRAINT fk_disbursements_loan FOREIGN KEY (loan_id) REFERENCES loans (loan_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_disbursements_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE SET NULL,
    CONSTRAINT chk_disbursements_status CHECK (status IN ('OTP_PENDING', 'COMPLETED', 'EXPIRED')),
    CONSTRAINT chk_disbursements_amount CHECK (amount > 0),
    CONSTRAINT chk_disbursements_otp_attempts CHECK (otp_attempts >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 7. payments
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payments (
    payment_id             BIGINT        NOT NULL AUTO_INCREMENT,
    payment_code           VARCHAR(30)   NOT NULL,
    client_transaction_id  VARCHAR(100)  NOT NULL,
    loan_id                BIGINT        NOT NULL,
    collector_id           BIGINT        NOT NULL,
    amount                 DECIMAL(12,2) NOT NULL,
    balance_before         DECIMAL(12,2) NOT NULL,
    balance_after          DECIMAL(12,2) NOT NULL,
    status                 VARCHAR(30)   NOT NULL,
    source                 VARCHAR(30)   NOT NULL,
    payment_date           DATETIME(6)   NOT NULL,
    created_at             DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_payments PRIMARY KEY (payment_id),
    CONSTRAINT uk_payments_code UNIQUE (payment_code),
    CONSTRAINT uk_payment_client_transaction UNIQUE (client_transaction_id),
    CONSTRAINT fk_payments_loan FOREIGN KEY (loan_id) REFERENCES loans (loan_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_payments_collector FOREIGN KEY (collector_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_payments_status CHECK (status IN ('ACCEPTED', 'REVERSED')),
    CONSTRAINT chk_payments_source CHECK (source IN ('ONLINE', 'OFFLINE_SYNC')),
    CONSTRAINT chk_payments_amount CHECK (amount > 0),
    CONSTRAINT chk_payments_balances CHECK (balance_before >= 0 AND balance_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 8. receipts
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS receipts (
    receipt_id      BIGINT      NOT NULL AUTO_INCREMENT,
    receipt_number  VARCHAR(40) NOT NULL,
    payment_id      BIGINT      NOT NULL,
    issued_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_receipts PRIMARY KEY (receipt_id),
    CONSTRAINT uk_receipt_number UNIQUE (receipt_number),
    CONSTRAINT uk_receipt_payment UNIQUE (payment_id),
    CONSTRAINT fk_receipts_payment FOREIGN KEY (payment_id) REFERENCES payments (payment_id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 9. reconciliations
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS reconciliations (
    reconciliation_id        BIGINT        NOT NULL AUTO_INCREMENT,
    reconciliation_date      DATE          NOT NULL,
    system_collection_total  DECIMAL(12,2) NOT NULL,
    actual_amount            DECIMAL(12,2) NOT NULL,
    difference               DECIMAL(12,2) NOT NULL,
    status                   VARCHAR(30)   NOT NULL,
    note                     VARCHAR(500)  NULL,
    reconciled_by            BIGINT        NOT NULL,
    reconciled_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_reconciliations PRIMARY KEY (reconciliation_id),
    CONSTRAINT uk_reconciliation_date UNIQUE (reconciliation_date),
    CONSTRAINT fk_reconciliations_user FOREIGN KEY (reconciled_by) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_reconciliations_status CHECK (status IN ('MATCHED', 'MISMATCH'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 10. loan_follow_ups
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS loan_follow_ups (
    note_id             BIGINT       NOT NULL AUTO_INCREMENT,
    loan_id             BIGINT       NOT NULL,
    collector_user_id   BIGINT       NOT NULL,
    outcome             VARCHAR(30)  NOT NULL,
    note                VARCHAR(500) NOT NULL,
    next_follow_up_date DATE         NULL,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_loan_follow_ups PRIMARY KEY (note_id),
    CONSTRAINT fk_followups_loan FOREIGN KEY (loan_id) REFERENCES loans (loan_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_followups_collector FOREIGN KEY (collector_user_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_followups_outcome CHECK (outcome IN ('CONTACTED', 'PROMISED_TO_PAY', 'NO_ANSWER', 'NOT_HOME', 'OTHER')),
    INDEX idx_followup_loan_created (loan_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 11. audit_logs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS audit_logs (
    audit_id        BIGINT        NOT NULL AUTO_INCREMENT,
    actor_user_id   BIGINT        NULL,
    actor_email     VARCHAR(150)  NULL,
    actor_role      VARCHAR(30)   NULL,
    action          VARCHAR(60)   NOT NULL,
    entity_type     VARCHAR(50)   NOT NULL,
    entity_id       BIGINT        NOT NULL,
    reference_code  VARCHAR(100)  NULL,
    description     VARCHAR(1000) NULL,
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_audit_logs PRIMARY KEY (audit_id),
    CONSTRAINT chk_audit_action CHECK (action IN (
        'BORROWER_APPROVED',
        'BORROWER_REJECTED',
        'LOAN_APPLICATION_CREATED',
        'LOAN_APPROVED',
        'LOAN_REJECTED',
        'DISBURSEMENT_COMPLETED',
        'PAYMENT_RECORDED',
        'RECONCILIATION_CREATED',
        'MANAGER_CREATED',
        'MANAGER_ACTIVATED',
        'MANAGER_DEACTIVATED',
        'COLLECTOR_ASSIGNED',
        'COLLECTOR_REASSIGNED',
        'FOLLOW_UP_RECORDED',
        'COLLECTOR_CREATED',
        'COLLECTOR_ACTIVATED',
        'COLLECTOR_DEACTIVATED',
        'STAFF_APPLICATION_APPROVED',
        'STAFF_APPLICATION_REJECTED',
        'STAFF_COMPLAINT_CREATED',
        'STAFF_COMPLAINT_REVIEWED',
        'STAFF_RESET_INVITED',
        'STAFF_PASSWORD_RESET',
        'BORROWER_TERMS_ACCEPTED',
        'BORROWER_TERMS_DECLINED',
        'BORROWER_LOAN_CANCELLED',
        'BORROWER_PROFILE_UPDATED',
        'BORROWER_PASSWORD_CHANGED',
        'BORROWER_NOTIFICATION_PREFERENCES_UPDATED',
        'BORROWER_COMPLAINT_CREATED',
        'BORROWER_COMPLAINT_EVIDENCE_ADDED'
    )),
    INDEX idx_audit_entity (entity_type, entity_id),
    INDEX idx_audit_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 12. notifications
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    notification_id    BIGINT        NOT NULL AUTO_INCREMENT,
    recipient_user_id  BIGINT        NOT NULL,
    type               VARCHAR(50)   NOT NULL,
    title              VARCHAR(150)  NOT NULL,
    message            VARCHAR(1000) NOT NULL,
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at            DATETIME(6)   NULL,
    CONSTRAINT pk_notifications PRIMARY KEY (notification_id),
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_user_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_notifications_type CHECK (type IN (
        'LOAN_APPLICATION_SUBMITTED',
        'LOAN_APPROVED',
        'LOAN_REJECTED',
        'PAYMENT_RECEIVED',
        'PAYMENT_DUE_REMINDER',
        'PAYMENT_OVERDUE'
    )),
    INDEX idx_notification_recipient (recipient_user_id),
    INDEX idx_notification_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 13. sms_notifications
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sms_notifications (
    sms_id                 BIGINT        NOT NULL AUTO_INCREMENT,
    payment_id             BIGINT        NOT NULL,
    recipient_phone        VARCHAR(20)   NOT NULL,
    message_body           VARCHAR(1000) NOT NULL,
    status                 VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    attempt_count          INT           NOT NULL DEFAULT 0,
    last_error             VARCHAR(500)  NULL,
    created_at             DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processing_started_at  DATETIME(6)   NULL,
    sent_at                DATETIME(6)   NULL,
    CONSTRAINT pk_sms_notifications PRIMARY KEY (sms_id),
    CONSTRAINT uk_sms_payment UNIQUE (payment_id),
    CONSTRAINT fk_sms_payment FOREIGN KEY (payment_id) REFERENCES payments (payment_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_sms_status CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    CONSTRAINT chk_sms_attempt_count CHECK (attempt_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 14. installment_reminder_logs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS installment_reminder_logs (
    reminder_id     BIGINT      NOT NULL AUTO_INCREMENT,
    installment_id  BIGINT      NOT NULL,
    reminder_type   VARCHAR(50) NOT NULL,
    sent_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_installment_reminder_logs PRIMARY KEY (reminder_id),
    CONSTRAINT uk_installment_reminder UNIQUE (installment_id, reminder_type),
    CONSTRAINT fk_reminder_installment FOREIGN KEY (installment_id) REFERENCES loan_installments (installment_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_reminder_type CHECK (reminder_type IN (
        'LOAN_APPLICATION_SUBMITTED',
        'LOAN_APPROVED',
        'LOAN_REJECTED',
        'PAYMENT_RECEIVED',
        'PAYMENT_DUE_REMINDER',
        'PAYMENT_OVERDUE'
    ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 15. borrower_complaints
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS borrower_complaints (
    complaint_id    BIGINT        NOT NULL AUTO_INCREMENT,
    user_id         BIGINT        NOT NULL,
    category        VARCHAR(40)   NOT NULL,
    subject         VARCHAR(150)  NOT NULL,
    description     VARCHAR(5000) NOT NULL,
    status          VARCHAR(25)   NOT NULL DEFAULT 'OPEN',
    owner_response  VARCHAR(5000) NULL,
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_borrower_complaints PRIMARY KEY (complaint_id),
    CONSTRAINT fk_borrower_complaints_user FOREIGN KEY (user_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    INDEX idx_borrower_complaints_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 16. borrower_complaint_evidence
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS borrower_complaint_evidence (
    evidence_id   BIGINT       NOT NULL AUTO_INCREMENT,
    complaint_id  BIGINT       NOT NULL,
    file_name     VARCHAR(180) NOT NULL,
    content_type  VARCHAR(40)  NOT NULL,
    size          BIGINT       NOT NULL,
    data          LONGBLOB     NOT NULL,
    CONSTRAINT pk_borrower_complaint_evidence PRIMARY KEY (evidence_id),
    CONSTRAINT fk_evidence_complaint FOREIGN KEY (complaint_id) REFERENCES borrower_complaints (complaint_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_evidence_size CHECK (size >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 17. borrower_notification_preferences
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS borrower_notification_preferences (
    id                     BIGINT      NOT NULL AUTO_INCREMENT,
    user_id                BIGINT      NOT NULL,
    loan_updates           BOOLEAN     NOT NULL DEFAULT TRUE,
    payment_reminders      BOOLEAN     NOT NULL DEFAULT TRUE,
    payment_notifications  BOOLEAN     NOT NULL DEFAULT TRUE,
    sms_alerts             BOOLEAN     NOT NULL DEFAULT FALSE,
    updated_at             DATETIME(6) NULL,
    CONSTRAINT pk_borrower_notification_preferences PRIMARY KEY (id),
    CONSTRAINT uk_borrower_notif_prefs_user UNIQUE (user_id),
    CONSTRAINT fk_notif_prefs_user FOREIGN KEY (user_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 18. staff_applications
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS staff_applications (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    full_name         VARCHAR(100) NOT NULL,
    email             VARCHAR(255) NOT NULL,
    phone             VARCHAR(15)  NOT NULL,
    nic               VARCHAR(12)  NOT NULL,
    requested_role    VARCHAR(30)  NOT NULL,
    password_hash     VARCHAR(100) NULL,
    status            VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    submitted_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at       DATETIME(6)  NULL,
    reviewer_id       BIGINT       NULL,
    reason            VARCHAR(500) NULL,
    approved_user_id  BIGINT       NULL,
    CONSTRAINT pk_staff_applications PRIMARY KEY (id),
    CONSTRAINT uk_staff_app_email UNIQUE (email),
    CONSTRAINT uk_staff_app_phone UNIQUE (phone),
    CONSTRAINT uk_staff_app_nic UNIQUE (nic),
    CONSTRAINT chk_staff_app_role CHECK (requested_role IN ('BORROWER', 'MANAGER', 'COLLECTOR', 'OWNER')),
    CONSTRAINT chk_staff_app_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 19. staff_complaints
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS staff_complaints (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    staff_user_id        BIGINT        NOT NULL,
    complainant_user_id  BIGINT        NOT NULL,
    category             VARCHAR(100)  NOT NULL,
    description          VARCHAR(2000) NOT NULL,
    evidence_reference   VARCHAR(500)  NULL,
    status               VARCHAR(30)   NOT NULL DEFAULT 'OPEN',
    created_at           DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at          DATETIME(6)   NULL,
    reviewer_id          BIGINT        NULL,
    review_notes         VARCHAR(1000) NULL,
    CONSTRAINT pk_staff_complaints PRIMARY KEY (id),
    CONSTRAINT chk_staff_complaint_status CHECK (status IN ('OPEN', 'INVESTIGATING', 'RESOLVED', 'DISMISSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 20. staff_password_resets
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS staff_password_resets (
    user_id     BIGINT      NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expires_at  DATETIME(6) NOT NULL,
    CONSTRAINT pk_staff_password_resets PRIMARY KEY (user_id),
    CONSTRAINT uk_staff_reset_token UNIQUE (token_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
