-- ============================================================================
-- QuickCash Backend - Query-Optimized Performance Indexes (MySQL 8)
-- ============================================================================
-- Each index corresponds to query patterns in com.quickcash.repository.*
-- Script is idempotent: safe to re-run without failing on existing indexes.
-- ============================================================================

USE quickcash_db;

DROP PROCEDURE IF EXISTS qc_create_index_if_missing;

DELIMITER $$
CREATE PROCEDURE qc_create_index_if_missing(
    IN p_table_name VARCHAR(64),
    IN p_index_name VARCHAR(64),
    IN p_index_cols VARCHAR(255)
)
BEGIN
    DECLARE v_count INT DEFAULT 0;

    SELECT COUNT(*)
    INTO v_count
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = p_table_name
      AND index_name = p_index_name;

    IF v_count = 0 THEN
        SET @ddl = CONCAT('CREATE INDEX ', p_index_name, ' ON ', p_table_name, ' (', p_index_cols, ')');
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- users: role-based listing (UserRepository.findByRoleOrderByUserIdAsc)
CALL qc_create_index_if_missing('users', 'idx_users_role_status', 'role, status');

-- borrowers: status filtering and pending counts (BorrowerRepository.findByStatus, countByStatus)
CALL qc_create_index_if_missing('borrowers', 'idx_borrowers_status', 'status');

-- loans: status counts, borrower loan lookups, and collector portfolio queries (LoanRepository)
CALL qc_create_index_if_missing('loans', 'idx_loans_status', 'status');
CALL qc_create_index_if_missing('loans', 'idx_loans_borrower_status', 'borrower_id, status');
CALL qc_create_index_if_missing('loans', 'idx_loans_collector_status', 'assigned_collector_id, status');

-- loan_installments: due date range, overdue scans, and collector due schedules (LoanInstallmentRepository)
CALL qc_create_index_if_missing('loan_installments', 'idx_installments_due_date', 'due_date');
CALL qc_create_index_if_missing('loan_installments', 'idx_installments_loan_due', 'loan_id, due_date');

-- payments: daily collections, collector date-range totals, and loan payment history (PaymentRepository)
CALL qc_create_index_if_missing('payments', 'idx_payments_loan_date', 'loan_id, payment_date');
CALL qc_create_index_if_missing('payments', 'idx_payments_status_date', 'status, payment_date');
CALL qc_create_index_if_missing('payments', 'idx_payments_collector_status_date', 'collector_id, status, payment_date');

-- notifications: unread count & inbox sorting (NotificationRepository)
CALL qc_create_index_if_missing('notifications', 'idx_notifications_recipient_read', 'recipient_user_id, read_at');

-- sms_notifications: outbox polling & stuck PROCESSING recovery (SmsNotificationRepository)
CALL qc_create_index_if_missing('sms_notifications', 'idx_sms_status_created', 'status, created_at');
CALL qc_create_index_if_missing('sms_notifications', 'idx_sms_status_processing_started', 'status, processing_started_at');

-- complaints & staff applications: owner review queues
CALL qc_create_index_if_missing('borrower_complaints', 'idx_borrower_complaints_status', 'status, created_at');
CALL qc_create_index_if_missing('staff_applications', 'idx_staff_applications_status', 'status, submitted_at');
CALL qc_create_index_if_missing('staff_complaints', 'idx_staff_complaints_staff_status', 'staff_user_id, status');

DROP PROCEDURE IF EXISTS qc_create_index_if_missing;
