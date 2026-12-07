-- ============================================================================
-- QuickCash Backend - Sample Development Seed Data (MySQL 8)
-- ============================================================================
-- Purpose : Populates realistic sample data across all 14 tables for local
--           development, QA testing, and demo environments.
-- Note    : Uses INSERT IGNORE and natural-key lookups so re-running is safe.
--           DO NOT use these sample accounts or placeholder hashes in production.
-- ============================================================================

USE quickcash_db;

-- Placeholder BCrypt hash for development/demo accounts only (rotate via API in prod)
SET @demo_bcrypt_hash = '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E0gJ8z2dR7u8y4vE3nX1kP0uW9Ke';

-- ----------------------------------------------------------------------------
-- 1. Users (Owner, Manager, Collector, 2 Borrowers)
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO users (full_name, email, phone, password, role, status)
VALUES
    ('System Owner',        'owner@quickcash.local',     '0771000001', @demo_bcrypt_hash, 'OWNER',     'ACTIVE'),
    ('Branch Manager',      'manager@quickcash.local',   '0771000002', @demo_bcrypt_hash, 'MANAGER',   'ACTIVE'),
    ('Field Collector',     'collector@quickcash.local', '0771000003', @demo_bcrypt_hash, 'COLLECTOR', 'ACTIVE'),
    ('Kasun Perera',        'kasun@quickcash.local',     '0771000004', @demo_bcrypt_hash, 'BORROWER',  'ACTIVE'),
    ('Nimali Silva',        'nimali@quickcash.local',    '0771000005', @demo_bcrypt_hash, 'BORROWER',  'ACTIVE');

SET @owner_id     = (SELECT user_id FROM users WHERE email = 'owner@quickcash.local');
SET @manager_id   = (SELECT user_id FROM users WHERE email = 'manager@quickcash.local');
SET @collector_id = (SELECT user_id FROM users WHERE email = 'collector@quickcash.local');
SET @kasun_uid    = (SELECT user_id FROM users WHERE email = 'kasun@quickcash.local');
SET @nimali_uid   = (SELECT user_id FROM users WHERE email = 'nimali@quickcash.local');

-- ----------------------------------------------------------------------------
-- 2. Borrowers
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO borrowers (
    user_id, borrower_code, nic, address, date_of_birth, gender, occupation, monthly_income, status
)
VALUES
    (@kasun_uid,  'BR-2026-0001', '199412345678', 'No. 42, Galle Road, Colombo 03', '1994-05-14', 'Male',   'Retail Shop Owner', 95000.00, 'APPROVED'),
    (@nimali_uid, 'BR-2026-0002', '199756781234', 'No. 18, Kandy Road, Kadawatha',  '1997-09-22', 'Female', 'Tailor',            65000.00, 'PENDING');

SET @kasun_bid  = (SELECT borrower_id FROM borrowers WHERE borrower_code = 'BR-2026-0001');
SET @nimali_bid = (SELECT borrower_id FROM borrowers WHERE borrower_code = 'BR-2026-0002');

-- ----------------------------------------------------------------------------
-- 3. Loans (1 ACTIVE loan with payments, 1 PENDING loan awaiting review)
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO loans (
    loan_code, borrower_id, requested_amount, approved_amount, purpose,
    repayment_months, interest_rate, outstanding_balance, status,
    application_date, reviewed_at, reviewed_by, assigned_collector_id,
    repayment_plan_type, total_repayment_amount, interest_amount, repayment_days
)
VALUES
    (
        'LN-2026-0001', @kasun_bid, 50000.00, 50000.00, 'Inventory restocking for retail shop',
        3, 10.00, 40000.00, 'ACTIVE',
        '2026-11-01 09:30:00.000000', '2026-11-01 11:00:00.000000', @manager_id, @collector_id,
        'MONTHLY_PRINCIPAL_ONLY', 55000.00, 5000.00, NULL
    ),
    (
        'LN-2026-0002', @nimali_bid, 30000.00, NULL, 'Sewing machine upgrade',
        2, NULL, NULL, 'PENDING',
        '2026-12-05 14:15:00.000000', NULL, NULL, NULL,
        'MONTHLY_PRINCIPAL_ONLY', NULL, NULL, NULL
    );

SET @loan_active_id  = (SELECT loan_id FROM loans WHERE loan_code = 'LN-2026-0001');
SET @loan_pending_id = (SELECT loan_id FROM loans WHERE loan_code = 'LN-2026-0002');

-- ----------------------------------------------------------------------------
-- 4. Guarantors
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO guarantors (loan_id, full_name, nic, phone, address, occupation)
VALUES
    (@loan_active_id,  'Ruwan Jayasinghe', '198911223344', '0772000001', 'No. 10, Temple Lane, Maharagama', 'Accountant'),
    (@loan_pending_id, 'Samanthi Fernando', '199133445566', '0772000002', 'No. 75, Negombo Road, Wattala',   'Nurse');

-- ----------------------------------------------------------------------------
-- 5. Loan Installments (3 installments for LN-2026-0001)
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO loan_installments (loan_id, installment_number, due_date, principal_due, interest_due, paid_amount)
VALUES
    (@loan_active_id, 1, '2026-12-01', 16666.67, 1666.67, 15000.00),
    (@loan_active_id, 2, '2027-01-01', 16666.67, 1666.67,     0.00),
    (@loan_active_id, 3, '2027-02-01', 16666.66, 1666.66,     0.00);

SET @inst_1_id = (
    SELECT installment_id
    FROM loan_installments
    WHERE loan_id = @loan_active_id AND installment_number = 1
);

-- ----------------------------------------------------------------------------
-- 6. Disbursements (OTP verified & completed for LN-2026-0001)
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO disbursements (
    loan_id, amount, otp_hash, otp_attempts, otp_expires_at, otp_verified_at, disbursed_at, confirmed_by, status
)
VALUES
    (
        @loan_active_id, 50000.00, @demo_bcrypt_hash, 1,
        '2026-11-01 11:15:00.000000', '2026-11-01 11:05:00.000000',
        '2026-11-01 11:05:30.000000', @manager_id, 'COMPLETED'
    );

-- ----------------------------------------------------------------------------
-- 7. Payments
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO payments (
    payment_code, client_transaction_id, loan_id, collector_id,
    amount, balance_before, balance_after, status, source, payment_date
)
VALUES
    (
        'PAY-2026-0001', 'seed-tx-2026-0001', @loan_active_id, @collector_id,
        15000.00, 55000.00, 40000.00, 'ACCEPTED', 'ONLINE', '2026-12-01 10:30:00.000000'
    );

SET @payment_1_id = (SELECT payment_id FROM payments WHERE payment_code = 'PAY-2026-0001');

-- ----------------------------------------------------------------------------
-- 8. Receipts
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO receipts (receipt_number, payment_id, issued_at)
VALUES
    ('RCP-2026-0001', @payment_1_id, '2026-12-01 10:30:05.000000');

-- ----------------------------------------------------------------------------
-- 9. Reconciliations
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO reconciliations (
    reconciliation_date, system_collection_total, actual_amount, difference, status, note, reconciled_by, reconciled_at
)
VALUES
    (
        '2026-12-01', 15000.00, 15000.00, 0.00, 'MATCHED',
        'Daily collection matched with cash handover', @manager_id, '2026-12-01 17:30:00.000000'
    );

-- ----------------------------------------------------------------------------
-- 10. Loan Follow Ups
-- ----------------------------------------------------------------------------
INSERT INTO loan_follow_ups (loan_id, collector_user_id, outcome, note, next_follow_up_date, created_at)
SELECT
    @loan_active_id, @collector_id, 'PROMISED_TO_PAY',
    'Borrower promised to settle remaining installment balance on Friday',
    '2026-12-11', '2026-12-02 15:00:00.000000'
WHERE NOT EXISTS (
    SELECT 1 FROM loan_follow_ups
    WHERE loan_id = @loan_active_id
      AND created_at = '2026-12-02 15:00:00.000000'
);

-- ----------------------------------------------------------------------------
-- 11. Notifications
-- ----------------------------------------------------------------------------
INSERT INTO notifications (recipient_user_id, type, title, message, created_at, read_at)
SELECT
    @kasun_uid, 'PAYMENT_RECEIVED', 'Payment Received',
    'Payment PAY-2026-0001 of LKR 15,000.00 was recorded for loan LN-2026-0001.',
    '2026-12-01 10:30:05.000000', NULL
WHERE NOT EXISTS (
    SELECT 1 FROM notifications
    WHERE recipient_user_id = @kasun_uid
      AND type = 'PAYMENT_RECEIVED'
      AND created_at = '2026-12-01 10:30:05.000000'
);

-- ----------------------------------------------------------------------------
-- 12. SMS Notifications
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO sms_notifications (
    payment_id, recipient_phone, message_body, status, attempt_count, last_error, created_at, sent_at
)
VALUES
    (
        @payment_1_id, '0771000004',
        'QuickCash: Payment of LKR 15,000.00 received for LN-2026-0001. Remaining balance: LKR 40,000.00.',
        'SENT', 1, NULL, '2026-12-01 10:30:01.000000', '2026-12-01 10:30:10.000000'
    );

-- ----------------------------------------------------------------------------
-- 13. Installment Reminder Logs
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO installment_reminder_logs (installment_id, reminder_type, sent_at)
VALUES
    (@inst_1_id, 'PAYMENT_DUE_REMINDER', '2026-11-30 08:00:00.000000');

-- ----------------------------------------------------------------------------
-- 14. Audit Logs
-- ----------------------------------------------------------------------------
INSERT INTO audit_logs (
    actor_user_id, actor_email, actor_role, action, entity_type, entity_id, reference_code, description, created_at
)
SELECT
    @manager_id, 'manager@quickcash.local', 'MANAGER',
    'LOAN_APPROVED', 'Loan', @loan_active_id, 'LN-2026-0001',
    'Approved loan LN-2026-0001 for LKR 50,000.00 and assigned collector',
    '2026-11-01 11:00:00.000000'
WHERE NOT EXISTS (
    SELECT 1 FROM audit_logs
    WHERE action = 'LOAN_APPROVED' AND reference_code = 'LN-2026-0001'
);

INSERT INTO audit_logs (
    actor_user_id, actor_email, actor_role, action, entity_type, entity_id, reference_code, description, created_at
)
SELECT
    @collector_id, 'collector@quickcash.local', 'COLLECTOR',
    'PAYMENT_RECORDED', 'Payment', @payment_1_id, 'PAY-2026-0001',
    'Recorded payment PAY-2026-0001 of LKR 15,000.00 for loan LN-2026-0001',
    '2026-12-01 10:30:00.000000'
WHERE NOT EXISTS (
    SELECT 1 FROM audit_logs
    WHERE action = 'PAYMENT_RECORDED' AND reference_code = 'PAY-2026-0001'
);
