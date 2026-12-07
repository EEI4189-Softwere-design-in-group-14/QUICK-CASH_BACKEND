-- ============================================================================
-- QuickCash Backend - Operational Reporting Views (MySQL 8)
-- ============================================================================
-- Provides read-only SQL views for loan portfolio monitoring, overdue
-- installments, collector daily collections, and reconciliation audits.
-- ============================================================================

USE quickcash_db;

-- ----------------------------------------------------------------------------
-- 1. Active & Historical Loan Portfolio Summary
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_loan_portfolio_summary AS
SELECT
    l.loan_id,
    l.loan_code,
    l.status                  AS loan_status,
    l.repayment_plan_type,
    b.borrower_code,
    u.full_name               AS borrower_name,
    u.phone                   AS borrower_phone,
    c.full_name               AS assigned_collector,
    l.requested_amount,
    l.approved_amount,
    l.interest_rate,
    l.interest_amount,
    l.total_repayment_amount,
    l.outstanding_balance,
    l.application_date,
    l.reviewed_at
FROM loans l
INNER JOIN borrowers b ON b.borrower_id = l.borrower_id
INNER JOIN users u     ON u.user_id = b.user_id
LEFT  JOIN users c     ON c.user_id = l.assigned_collector_id;

-- ----------------------------------------------------------------------------
-- 2. Overdue Unpaid Installments
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_overdue_installments AS
SELECT
    li.installment_id,
    l.loan_id,
    l.loan_code,
    b.borrower_code,
    u.full_name                                               AS borrower_name,
    u.phone                                                   AS borrower_phone,
    c.full_name                                               AS assigned_collector,
    li.installment_number,
    li.due_date,
    DATEDIFF(CURDATE(), li.due_date)                          AS days_overdue,
    li.principal_due,
    li.interest_due,
    (li.principal_due + li.interest_due)                      AS total_due,
    li.paid_amount,
    ((li.principal_due + li.interest_due) - li.paid_amount)   AS remaining_due
FROM loan_installments li
INNER JOIN loans l     ON l.loan_id = li.loan_id
INNER JOIN borrowers b ON b.borrower_id = l.borrower_id
INNER JOIN users u     ON u.user_id = b.user_id
LEFT  JOIN users c     ON c.user_id = l.assigned_collector_id
WHERE l.status = 'ACTIVE'
  AND li.due_date < CURDATE()
  AND li.paid_amount < (li.principal_due + li.interest_due);

-- ----------------------------------------------------------------------------
-- 3. Collector Daily Collection Summary (Accepted Payments)
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_collector_daily_collections AS
SELECT
    DATE(p.payment_date)  AS collection_date,
    u.user_id             AS collector_id,
    u.full_name           AS collector_name,
    COUNT(p.payment_id)   AS payment_count,
    SUM(p.amount)         AS total_collected
FROM payments p
INNER JOIN users u ON u.user_id = p.collector_id
WHERE p.status = 'ACCEPTED'
GROUP BY DATE(p.payment_date), u.user_id, u.full_name;

-- ----------------------------------------------------------------------------
-- 4. Daily Reconciliation vs Accepted Payments Audit View
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_daily_reconciliation_audit AS
SELECT
    r.reconciliation_id,
    r.reconciliation_date,
    r.system_collection_total,
    COALESCE(p_agg.computed_total, 0.00) AS live_accepted_payments_total,
    r.actual_amount,
    r.difference,
    r.status,
    u.full_name                          AS reconciled_by_name,
    r.reconciled_at
FROM reconciliations r
INNER JOIN users u ON u.user_id = r.reconciled_by
LEFT JOIN (
    SELECT
        DATE(payment_date) AS pay_date,
        SUM(amount)        AS computed_total
    FROM payments
    WHERE status = 'ACCEPTED'
    GROUP BY DATE(payment_date)
) p_agg ON p_agg.pay_date = r.reconciliation_date;
