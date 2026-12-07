-- ============================================================================
-- QuickCash Backend - Schema & Data Integrity Verification Script (MySQL 8)
-- ============================================================================
-- Run this read-only script to verify table presence, row counts, and data
-- invariants across quickcash_db.
-- ============================================================================

USE quickcash_db;

-- 1. Verify all 14 expected tables exist
SELECT
    table_name,
    engine,
    table_collation,
    table_rows
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_type = 'BASE TABLE'
ORDER BY table_name;

-- 2. Check for negative balances or overpaid installments (expected: 0 rows)
SELECT loan_id, loan_code, outstanding_balance
FROM loans
WHERE outstanding_balance < 0;

SELECT installment_id, loan_id, installment_number, principal_due, interest_due, paid_amount
FROM loan_installments
WHERE paid_amount > (principal_due + interest_due)
   OR paid_amount < 0;

-- 3. Check for accepted payments missing a receipt or SMS notification (expected: 0 rows)
SELECT p.payment_id, p.payment_code
FROM payments p
LEFT JOIN receipts r ON r.payment_id = p.payment_id
WHERE p.status = 'ACCEPTED'
  AND r.receipt_id IS NULL;

SELECT p.payment_id, p.payment_code
FROM payments p
LEFT JOIN sms_notifications s ON s.payment_id = p.payment_id
WHERE p.status = 'ACCEPTED'
  AND s.sms_id IS NULL;

-- 4. Check for active loans missing installments (expected: 0 rows)
SELECT l.loan_id, l.loan_code
FROM loans l
LEFT JOIN loan_installments li ON li.loan_id = l.loan_id
WHERE l.status = 'ACTIVE'
GROUP BY l.loan_id, l.loan_code
HAVING COUNT(li.installment_id) = 0;

-- 5. Summary of SMS outbox queue status
SELECT status, COUNT(*) AS message_count
FROM sms_notifications
GROUP BY status
ORDER BY status;
