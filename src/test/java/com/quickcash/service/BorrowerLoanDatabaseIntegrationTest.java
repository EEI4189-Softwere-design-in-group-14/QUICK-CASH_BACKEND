package com.quickcash.service;

import com.quickcash.dto.LoanApplicationRequest;
import com.quickcash.dto.LoanApprovalRequest;
import com.quickcash.dto.LoanRejectionRequest;
import com.quickcash.entity.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/quickcash_test_db",
        "spring.datasource.username=root",
        "spring.datasource.password=${DB_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=update",
        "jwt.secret=quickcash-kan54-integration-test-secret-only-2026",
        "jwt.expiration=86400000",
        "quickcash.sms.provider=mock",
        "quickcash.sms.dispatch-enabled=false"
})
@ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(
        named = "QUICKCASH_DB_TESTS",
        matches = "true"
)
class BorrowerLoanDatabaseIntegrationTest {

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private BorrowerService borrowerService;

    @Autowired
    private LoanService loanService;

    // Prevent real OTP delivery during automated testing.
    @MockitoBean
    private OtpDeliveryService otpDeliveryService;

    private Long borrowerId;
    private Long borrowerUserId;
    private Long managerUserId;

    private String borrowerEmail;
    private String managerEmail;

    // ============================================
    // TEST DATABASE AND TEST DATA
    // ============================================

    @BeforeEach
    void setUp() {

        transactions.executeWithoutResult(status -> {

            String database = (String) em
                    .createNativeQuery("SELECT DATABASE()")
                    .getSingleResult();

            assertEquals(
                    "quickcash_test_db",
                    database,
                    "STOP: Refusing to use a non-test database!"
            );
        });

        createTestData();
    }

    private void createTestData() {

        transactions.executeWithoutResult(status -> {

            String id = String.format(
                    "%08d",
                    Math.floorMod(
                            UUID.randomUUID()
                                    .getLeastSignificantBits(),
                            100_000_000L
                    )
            );

            borrowerEmail =
                    "kan54-borrower-" + id + "@example.test";

            managerEmail =
                    "kan54-manager-" + id + "@example.test";

            User borrowerUser = new User();

            borrowerUser.setFullName(
                    "KAN54 Test Borrower"
            );
            borrowerUser.setEmail(borrowerEmail);
            borrowerUser.setPhone("07" + id);
            borrowerUser.setPassword("test-only");
            borrowerUser.setRole(Role.BORROWER);
            borrowerUser.setStatus(UserStatus.PENDING);

            em.persist(borrowerUser);

            User manager = new User();

            manager.setFullName("KAN54 Test Manager");
            manager.setEmail(managerEmail);
            manager.setPhone("08" + id);
            manager.setPassword("test-only");
            manager.setRole(Role.MANAGER);
            manager.setStatus(UserStatus.ACTIVE);

            em.persist(manager);

            Borrower borrower = new Borrower();

            borrower.setUser(borrowerUser);
            borrower.setBorrowerCode("BR-K54-" + id);
            borrower.setNic("1999" + id);
            borrower.setAddress("Integration test address");
            borrower.setStatus(BorrowerStatus.PENDING);

            em.persist(borrower);

            em.flush();

            borrowerId = borrower.getBorrowerId();
            borrowerUserId = borrowerUser.getUserId();
            managerUserId = manager.getUserId();
        });
    }

    // ============================================
    // TEST 1
    // CONCURRENT BORROWER APPROVAL
    // ============================================

    @Test
    void concurrentBorrowerApprovalsSucceedOnlyOnce()
            throws Exception {

        List<Integer> results = race(
                () -> borrowerService.approveBorrower(
                        borrowerId
                ),
                () -> borrowerService.approveBorrower(
                        borrowerId
                )
        );

        assertOneSuccessAndOneConflict(results);

        transactions.executeWithoutResult(status -> {

            Borrower borrower =
                    em.find(Borrower.class, borrowerId);

            User user =
                    em.find(User.class, borrowerUserId);

            assertEquals(
                    BorrowerStatus.APPROVED,
                    borrower.getStatus()
            );

            assertEquals(
                    UserStatus.ACTIVE,
                    user.getStatus()
            );
        });
    }

    // ============================================
    // TEST 2
    // CONCURRENT BORROWER APPROVAL AND REJECTION
    // ============================================

    @Test
    void concurrentBorrowerApprovalAndRejection()
            throws Exception {

        List<Integer> results = race(
                () -> borrowerService.approveBorrower(
                        borrowerId
                ),
                () -> borrowerService.rejectBorrower(
                        borrowerId
                )
        );

        assertOneSuccessAndOneConflict(results);

        transactions.executeWithoutResult(status -> {

            Borrower borrower =
                    em.find(Borrower.class, borrowerId);

            User user =
                    em.find(User.class, borrowerUserId);

            if (results.get(0) == 200) {

                assertEquals(
                        BorrowerStatus.APPROVED,
                        borrower.getStatus()
                );

                assertEquals(
                        UserStatus.ACTIVE,
                        user.getStatus()
                );

            } else {

                assertEquals(
                        BorrowerStatus.REJECTED,
                        borrower.getStatus()
                );

                assertEquals(
                        UserStatus.REJECTED,
                        user.getStatus()
                );
            }
        });
    }

    // ============================================
    // TEST 3
    // DUPLICATE LOAN APPLICATION PREVENTION
    // ============================================

    @Test
    void concurrentLoanApplicationsCreateOnlyOneLoan()
            throws Exception {

        borrowerService.approveBorrower(borrowerId);

        List<Integer> results = race(
                () -> loanService.applyForLoan(
                        borrowerEmail,
                        createApplicationRequest()
                ),
                () -> loanService.applyForLoan(
                        borrowerEmail,
                        createApplicationRequest()
                )
        );

        assertOneSuccessAndOneConflict(results);

        transactions.executeWithoutResult(status -> {

            List<Loan> loans = em.createQuery(
                            """
                            SELECT l FROM Loan l
                            WHERE l.borrower.borrowerId = :id
                            """,
                            Loan.class
                    )
                    .setParameter("id", borrowerId)
                    .getResultList();

            assertEquals(
                    1,
                    loans.size(),
                    "Only one loan application must exist"
            );

            Loan loan = loans.getFirst();

            assertEquals(
                    LoanStatus.PENDING,
                    loan.getStatus()
            );

            Long guarantorCount = em.createQuery(
                            """
                            SELECT COUNT(g) FROM Guarantor g
                            WHERE g.loan.loanId = :id
                            """,
                            Long.class
                    )
                    .setParameter("id", loan.getLoanId())
                    .getSingleResult();

            assertEquals(1L, guarantorCount);
        });
    }

    // ============================================
    // TEST 4
    // CONCURRENT LOAN APPROVAL
    // ============================================

    @Test
    void concurrentLoanApprovalsSucceedOnlyOnce()
            throws Exception {

        Long loanId = createPendingLoan();

        List<Integer> results = race(
                () -> loanService.approveLoan(
                        loanId,
                        managerEmail,
                        createApprovalRequest()
                ),
                () -> loanService.approveLoan(
                        loanId,
                        managerEmail,
                        createApprovalRequest()
                )
        );

        assertOneSuccessAndOneConflict(results);

        verifyLoanReview(
                loanId,
                LoanStatus.APPROVED,
                AuditAction.LOAN_APPROVED,
                NotificationType.LOAN_APPROVED
        );
    }

    // ============================================
    // TEST 5
    // CONCURRENT LOAN APPROVAL AND REJECTION
    // ============================================

    @Test
    void concurrentLoanApprovalAndRejection()
            throws Exception {

        Long loanId = createPendingLoan();

        List<Integer> results = race(
                () -> loanService.approveLoan(
                        loanId,
                        managerEmail,
                        createApprovalRequest()
                ),
                () -> loanService.rejectLoan(
                        loanId,
                        managerEmail,
                        createRejectionRequest()
                )
        );

        assertOneSuccessAndOneConflict(results);

        if (results.get(0) == 200) {

            verifyLoanReview(
                    loanId,
                    LoanStatus.APPROVED,
                    AuditAction.LOAN_APPROVED,
                    NotificationType.LOAN_APPROVED
            );

        } else {

            verifyLoanReview(
                    loanId,
                    LoanStatus.REJECTED,
                    AuditAction.LOAN_REJECTED,
                    NotificationType.LOAN_REJECTED
            );
        }
    }

    // ============================================
    // VERIFY DATABASE RECORDS
    // ============================================

    private void verifyLoanReview(
            Long loanId,
            LoanStatus expectedStatus,
            AuditAction expectedAction,
            NotificationType expectedNotification
    ) {

        transactions.executeWithoutResult(status -> {

            Loan loan = em.find(Loan.class, loanId);

            assertEquals(
                    expectedStatus,
                    loan.getStatus()
            );

            assertNotNull(loan.getReviewedAt());

            assertNotNull(loan.getReviewedBy());

            assertEquals(
                    managerUserId,
                    loan.getReviewedBy().getUserId()
            );

            if (expectedStatus == LoanStatus.APPROVED) {

                assertEquals(
                        0,
                        new BigDecimal("8000.00")
                                .compareTo(
                                        loan.getApprovedAmount()
                                )
                );

                assertNull(loan.getRejectionReason());

            } else {

                assertEquals(
                        "Insufficient documents",
                        loan.getRejectionReason()
                );
            }

            // Check correct audit action.

            Long auditCount = em.createQuery(
                            """
                            SELECT COUNT(a) FROM AuditLog a
                            WHERE a.entityType = 'LOAN'
                            AND a.entityId = :id
                            AND a.action = :action
                            """,
                            Long.class
                    )
                    .setParameter("id", loanId)
                    .setParameter("action", expectedAction)
                    .getSingleResult();

            assertEquals(
                    1L,
                    auditCount,
                    "Only one matching audit record must exist"
            );

            // No duplicate or contradictory audit records.

            Long totalReviewAudits = em.createQuery(
                            """
                            SELECT COUNT(a) FROM AuditLog a
                            WHERE a.entityType = 'LOAN'
                            AND a.entityId = :id
                            AND a.action IN :actions
                            """,
                            Long.class
                    )
                    .setParameter("id", loanId)
                    .setParameter(
                            "actions",
                            List.of(
                                    AuditAction.LOAN_APPROVED,
                                    AuditAction.LOAN_REJECTED
                            )
                    )
                    .getSingleResult();

            assertEquals(1L, totalReviewAudits);

            // Check correct borrower notification.

            Long notificationCount = em.createQuery(
                            """
                            SELECT COUNT(n) FROM Notification n
                            WHERE n.recipient.userId = :id
                            AND n.type = :type
                            """,
                            Long.class
                    )
                    .setParameter("id", borrowerUserId)
                    .setParameter("type", expectedNotification)
                    .getSingleResult();

            assertEquals(
                    1L,
                    notificationCount,
                    "Only one matching notification must exist"
            );

            Long totalReviewNotifications = em.createQuery(
                            """
                            SELECT COUNT(n) FROM Notification n
                            WHERE n.recipient.userId = :id
                            AND n.type IN :types
                            """,
                            Long.class
                    )
                    .setParameter("id", borrowerUserId)
                    .setParameter(
                            "types",
                            List.of(
                                    NotificationType.LOAN_APPROVED,
                                    NotificationType.LOAN_REJECTED
                            )
                    )
                    .getSingleResult();

            assertEquals(1L, totalReviewNotifications);
        });
    }

    // ============================================
    // CONCURRENT EXECUTION
    // ============================================

    private List<Integer> race(
            Runnable firstAction,
            Runnable secondAction
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch ready =
                new CountDownLatch(2);

        CountDownLatch start =
                new CountDownLatch(1);

        try {

            Future<Integer> first = executor.submit(
                    () -> execute(
                            firstAction,
                            ready,
                            start
                    )
            );

            Future<Integer> second = executor.submit(
                    () -> execute(
                            secondAction,
                            ready,
                            start
                    )
            );

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Concurrent workers failed to start"
            );

            start.countDown();

            return List.of(
                    first.get(30, TimeUnit.SECONDS),
                    second.get(30, TimeUnit.SECONDS)
            );

        } finally {

            start.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            10,
                            TimeUnit.SECONDS
                    ),
                    "Concurrent workers failed to terminate"
            );
        }
    }

    private Integer execute(
            Runnable action,
            CountDownLatch ready,
            CountDownLatch start
    ) throws InterruptedException {

        ready.countDown();

        if (!start.await(10, TimeUnit.SECONDS)) {

            throw new IllegalStateException(
                    "Worker start timeout"
            );
        }

        try {

            action.run();

            // Represents successful service execution.
            return 200;

        } catch (ResponseStatusException exception) {

            return exception.getStatusCode().value();
        }
    }

    private void assertOneSuccessAndOneConflict(
            List<Integer> results
    ) {

        assertEquals(
                List.of(200, 409),
                results.stream()
                        .sorted()
                        .toList(),
                "Exactly one request must succeed"
        );
    }

    // ============================================
    // REQUEST HELPERS
    // ============================================

    private Long createPendingLoan() {

        borrowerService.approveBorrower(borrowerId);

        return loanService.applyForLoan(
                borrowerEmail,
                createApplicationRequest()
        ).getLoanId();
    }

    private LoanApplicationRequest createApplicationRequest() {

        LoanApplicationRequest request =
                new LoanApplicationRequest();

        request.setRequestedAmount(
                new BigDecimal("10000.00")
        );

        request.setPurpose("KAN54 integration test");
        request.setRepaymentMonths(3);

        request.setGuarantorFullName(
                "Integration Test Guarantor"
        );

        request.setGuarantorNic("199012345678");
        request.setGuarantorPhone("0771234567");
        request.setGuarantorAddress("Test address");
        request.setGuarantorOccupation("Employee");

        return request;
    }

    private LoanApprovalRequest createApprovalRequest() {

        LoanApprovalRequest request =
                new LoanApprovalRequest();

        request.setApprovedAmount(
                new BigDecimal("8000.00")
        );

        request.setInterestRate(
                new BigDecimal("5.00")
        );

        request.setRepaymentPlanType(
                "MONTHLY_PRINCIPAL_ONLY"
        );

        return request;
    }

    private LoanRejectionRequest createRejectionRequest() {

        LoanRejectionRequest request =
                new LoanRejectionRequest();

        request.setReason("Insufficient documents");

        return request;
    }

    // ============================================
    // CLEANUP ONLY TEST RECORDS
    // ============================================

    @AfterEach
    void cleanUp() {

        if (borrowerId == null) {
            return;
        }

        transactions.executeWithoutResult(status -> {

            em.createQuery(
                            """
                            DELETE FROM Notification n
                            WHERE n.recipient.userId = :id
                            """
                    )
                    .setParameter("id", borrowerUserId)
                    .executeUpdate();

            em.createQuery(
                            """
                            DELETE FROM AuditLog a
                            WHERE a.actorUserId = :id
                            """
                    )
                    .setParameter("id", managerUserId)
                    .executeUpdate();

            List<Loan> loans = em.createQuery(
                            """
                            SELECT l FROM Loan l
                            WHERE l.borrower.borrowerId = :id
                            """,
                            Loan.class
                    )
                    .setParameter("id", borrowerId)
                    .getResultList();

            for (Loan loan : loans) {

                em.createQuery(
                                """
                                DELETE FROM Guarantor g
                                WHERE g.loan.loanId = :id
                                """
                        )
                        .setParameter(
                                "id",
                                loan.getLoanId()
                        )
                        .executeUpdate();

                em.remove(loan);
            }

            em.flush();

            Borrower borrower =
                    em.find(Borrower.class, borrowerId);

            if (borrower != null) {
                em.remove(borrower);
            }

            em.flush();

            User borrowerUser =
                    em.find(User.class, borrowerUserId);

            if (borrowerUser != null) {
                em.remove(borrowerUser);
            }

            User manager =
                    em.find(User.class, managerUserId);

            if (manager != null) {
                em.remove(manager);
            }

            em.flush();
        });
    }
}