package com.quickcash.service;

import com.quickcash.dto.PaymentRequest;
import com.quickcash.dto.PaymentResponse;
import com.quickcash.entity.*;
import com.quickcash.repository.LoanInstallmentRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/quickcash_test_db",
        "spring.datasource.username=root",
        "spring.datasource.password=${DB_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=update",
        "jwt.secret=quickcash-kan133-financial-test-secret-only-2026",
        "jwt.expiration=86400000",
        "quickcash.sms.provider=mock",
        "quickcash.sms.dispatch-enabled=false"
})
@ActiveProfiles("integration")
@Transactional
@Rollback
@EnabledIfEnvironmentVariable(
        named = "QUICKCASH_DB_TESTS",
        matches = "true"
)
class LoanFinancialDatabaseIntegrationTest {

    @Autowired
    private EntityManager em;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private InstallmentScheduleService scheduleService;

    @Autowired
    private LoanInstallmentRepository installmentRepository;

    private static final LocalDate DISBURSEMENT_DATE =
            LocalDate.of(2026, 11, 1);

    record TestData(
            Long loanId,
            Long collectorId,
            String collectorEmail,
            BigDecimal initialBalance
    ) {}

    // =============================================
    // TEST DATABASE SAFETY
    // =============================================

    @BeforeEach
    void verifyTestDatabase() {

        String database = (String) em
                .createNativeQuery("SELECT DATABASE()")
                .getSingleResult();

        assertEquals(
                "quickcash_test_db",
                database,
                "STOP: Refusing to use a non-test database!"
        );
    }

    // =============================================
    // TEST 1 - DAILY LOAN COMPLETE PAYMENT FLOW
    // =============================================

    @Test
    void dailyLoanPartialAndFinalPaymentAreConsistent() {

        TestData data = createTestData(true);

        assertFinancialState(
                data,
                "1200.02",
                "0.00",
                0,
                LoanStatus.ACTIVE
        );

        // First partial payment.
        PaymentResponse first = recordPayment(
                data,
                "200.00",
                newTransactionId()
        );

        assertMoney(
                "1200.02",
                first.getBalanceBefore()
        );

        assertMoney(
                "1000.02",
                first.getBalanceAfter()
        );

        assertFinancialState(
                data,
                "1000.02",
                "200.00",
                1,
                LoanStatus.ACTIVE
        );

        List<LoanInstallment> installments =
                installmentRepository
                        .findByLoanLoanIdOrderByInstallmentNumberAsc(
                                data.loanId()
                        );

        assertEquals(7, installments.size());

        assertMoney(
                "171.43",
                installments.get(0).getPaidAmount()
        );

        assertMoney(
                "28.57",
                installments.get(1).getPaidAmount()
        );

        // Second payment completes the next installment
        // and partially pays another installment.

        PaymentResponse second = recordPayment(
                data,
                "300.00",
                newTransactionId()
        );

        assertMoney(
                "1000.02",
                second.getBalanceBefore()
        );

        assertMoney(
                "700.02",
                second.getBalanceAfter()
        );

        assertFinancialState(
                data,
                "700.02",
                "500.00",
                2,
                LoanStatus.ACTIVE
        );

        // Complete the loan.
        PaymentResponse finalPayment = recordPayment(
                data,
                "700.02",
                newTransactionId()
        );

        assertMoney(
                "0.00",
                finalPayment.getBalanceAfter()
        );

        assertFinancialState(
                data,
                "0.00",
                "1200.02",
                3,
                LoanStatus.COMPLETED
        );
    }

    // =============================================
    // TEST 2 - MONTHLY PRINCIPAL-ONLY LOAN
    // =============================================

    @Test
    void monthlyLoanPaymentsPreserveExactBalance() {

        TestData data = createTestData(false);

        assertFinancialState(
                data,
                "1000.01",
                "0.00",
                0,
                LoanStatus.ACTIVE
        );

        recordPayment(
                data,
                "333.33",
                newTransactionId()
        );

        assertFinancialState(
                data,
                "666.68",
                "333.33",
                1,
                LoanStatus.ACTIVE
        );

        recordPayment(
                data,
                "666.68",
                newTransactionId()
        );

        assertFinancialState(
                data,
                "0.00",
                "1000.01",
                2,
                LoanStatus.COMPLETED
        );
    }

    // =============================================
    // TEST 3 - DUPLICATE PAYMENT RETRY
    // =============================================

    @Test
    void duplicatePaymentDoesNotDeductBalanceTwice() {

        TestData data = createTestData(true);

        String transactionId =
                newTransactionId();

        PaymentResponse first = recordPayment(
                data,
                "150.25",
                transactionId
        );

        assertFinancialState(
                data,
                "1049.77",
                "150.25",
                1,
                LoanStatus.ACTIVE
        );

        PaymentResponse retry = recordPayment(
                data,
                "150.25",
                transactionId
        );

        assertEquals(
                first.getPaymentId(),
                retry.getPaymentId()
        );

        assertFinancialState(
                data,
                "1049.77",
                "150.25",
                1,
                LoanStatus.ACTIVE
        );
    }

    // =============================================
    // TEST 4 - OVERDUE INSTALLMENT BALANCE
    // =============================================

    @Test
    void overdueQueryReturnsOnlyUnpaidInstallments() {

        TestData data = createTestData(true);

        // Pays first full installment and part
        // of the second installment.

        recordPayment(
                data,
                "200.00",
                newTransactionId()
        );

        em.flush();
        em.clear();

        LocalDate asOfDate =
                DISBURSEMENT_DATE.plusDays(3);

        List<LoanInstallment> due =
                installmentRepository.findDueForCollector(
                        data.collectorId(),
                        LoanStatus.ACTIVE,
                        asOfDate
                );

        assertEquals(2, due.size());

        // Fully paid first installment must not appear.
        assertEquals(
                2,
                due.get(0).getInstallmentNumber()
        );

        assertEquals(
                3,
                due.get(1).getInstallmentNumber()
        );

        BigDecimal secondRemaining =
                due.get(0).getTotalDue()
                        .subtract(
                                due.get(0).getPaidAmount()
                        );

        assertMoney(
                "142.86",
                secondRemaining
        );

        // Manager overdue excludes installments
        // that are due today.

        List<LoanInstallment> overdue =
                installmentRepository
                        .findManagerOverdueInstallments(
                                LoanStatus.ACTIVE,
                                asOfDate
                        )
                        .stream()
                        .filter(item ->
                                item.getLoan()
                                        .getLoanId()
                                        .equals(data.loanId())
                        )
                        .toList();

        assertEquals(1, overdue.size());

        assertEquals(
                2,
                overdue.getFirst()
                        .getInstallmentNumber()
        );

        assertMoney(
                "142.86",
                overdue.getFirst()
                        .getTotalDue()
                        .subtract(
                                overdue.getFirst()
                                        .getPaidAmount()
                        )
        );

        assertFinancialState(
                data,
                "1000.02",
                "200.00",
                1,
                LoanStatus.ACTIVE
        );
    }

    // =============================================
    // TEST 5 - OVERPAYMENT PREVENTION
    // =============================================

    @Test
    void overpaymentDoesNotChangeFinancialRecords() {

        TestData data = createTestData(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recordPayment(
                        data,
                        "1200.03",
                        newTransactionId()
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertFinancialState(
                data,
                "1200.02",
                "0.00",
                0,
                LoanStatus.ACTIVE
        );
    }

    // =============================================
    // CREATE ISOLATED TEST RECORDS
    // =============================================

    private TestData createTestData(boolean daily) {

        String id = String.format(
                "%08d",
                Math.floorMod(
                        UUID.randomUUID()
                                .getLeastSignificantBits(),
                        100_000_000L
                )
        );

        User borrowerUser = new User();

        borrowerUser.setFullName(
                "KAN133 Test Borrower"
        );

        borrowerUser.setEmail(
                "kan133-borrower-" + id
                        + "@example.test"
        );

        borrowerUser.setPhone("07" + id);
        borrowerUser.setPassword("test-only");
        borrowerUser.setRole(Role.BORROWER);
        borrowerUser.setStatus(UserStatus.ACTIVE);

        em.persist(borrowerUser);

        User collector = new User();

        collector.setFullName(
                "KAN133 Test Collector"
        );

        collector.setEmail(
                "kan133-collector-" + id
                        + "@example.test"
        );

        collector.setPhone("08" + id);
        collector.setPassword("test-only");
        collector.setRole(Role.COLLECTOR);
        collector.setStatus(UserStatus.ACTIVE);

        em.persist(collector);

        Borrower borrower = new Borrower();

        borrower.setUser(borrowerUser);
        borrower.setBorrowerCode("BR-133-" + id);
        borrower.setNic("1998" + id);
        borrower.setAddress("Test address");
        borrower.setStatus(BorrowerStatus.APPROVED);

        em.persist(borrower);

        BigDecimal principal =
                daily
                        ? new BigDecimal("1000.00")
                        : new BigDecimal("1000.01");

        BigDecimal initialBalance =
                daily
                        ? new BigDecimal("1200.02")
                        : principal;

        Loan loan = new Loan();

        loan.setLoanCode("LN-133-" + id);

        loan.setBorrower(borrower);

        loan.setAssignedCollector(collector);

        loan.setRequestedAmount(principal);
        loan.setApprovedAmount(principal);

        loan.setOutstandingBalance(
                initialBalance
        );

        loan.setPurpose(
                "KAN133 financial integration test"
        );

        loan.setRepaymentMonths(3);

        loan.setStatus(LoanStatus.ACTIVE);

        if (daily) {

            loan.setRepaymentPlanType(
                    "DAILY_FIXED_TOTAL"
            );

            loan.setTotalRepaymentAmount(
                    initialBalance
            );

            loan.setRepaymentDays(7);

            loan.setInterestAmount(
                    new BigDecimal("200.02")
            );

            loan.setInterestRate(
                    new BigDecimal("20.00")
            );

        } else {

            loan.setRepaymentPlanType(
                    "MONTHLY_PRINCIPAL_ONLY"
            );

            loan.setInterestRate(BigDecimal.ZERO);
        }

        em.persist(loan);
        em.flush();

        if (daily) {

            scheduleService.createDailySchedule(
                    loan,
                    DISBURSEMENT_DATE
            );

        } else {

            scheduleService.createMonthlySchedule(
                    loan,
                    DISBURSEMENT_DATE
            );
        }

        em.flush();

        TestData data = new TestData(
                loan.getLoanId(),
                collector.getUserId(),
                collector.getEmail(),
                initialBalance
        );

        em.clear();

        return data;
    }

    // =============================================
    // PAYMENT HELPER
    // =============================================

    private PaymentResponse recordPayment(
            TestData data,
            String amount,
            String transactionId
    ) {

        PaymentRequest request =
                new PaymentRequest();

        request.setLoanId(data.loanId());

        request.setAmount(
                new BigDecimal(amount)
        );

        request.setClientTransactionId(
                transactionId
        );

        PaymentResponse response =
                paymentService.recordPayment(
                        data.collectorEmail(),
                        request,
                        PaymentSource.ONLINE
                );

        em.flush();
        em.clear();

        return response;
    }

    // =============================================
    // VERIFY FINANCIAL CONSISTENCY
    // =============================================

    private void assertFinancialState(
            TestData data,
            String expectedBalance,
            String expectedPaid,
            int expectedPaymentCount,
            LoanStatus expectedStatus
    ) {

        em.flush();
        em.clear();

        Loan loan = em.find(
                Loan.class,
                data.loanId()
        );

        assertNotNull(loan);

        assertEquals(
                expectedStatus,
                loan.getStatus()
        );

        assertMoney(
                expectedBalance,
                loan.getOutstandingBalance()
        );

        List<Payment> payments = em.createQuery(
                        """
                        SELECT p FROM Payment p
                        WHERE p.loan.loanId = :id
                        ORDER BY p.paymentId
                        """,
                        Payment.class
                )
                .setParameter("id", data.loanId())
                .getResultList();

        assertEquals(
                expectedPaymentCount,
                payments.size()
        );

        BigDecimal totalCollected = payments.stream()
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertMoney(
                expectedPaid,
                totalCollected
        );

        // Initial balance = collected + outstanding.
        assertEquals(
                0,
                data.initialBalance().compareTo(
                        totalCollected.add(
                                loan.getOutstandingBalance()
                        )
                )
        );

        // Verify payment balance chain.
        BigDecimal runningBalance =
                data.initialBalance();

        for (Payment payment : payments) {

            assertEquals(
                    0,
                    runningBalance.compareTo(
                            payment.getBalanceBefore()
                    )
            );

            runningBalance =
                    runningBalance.subtract(
                            payment.getAmount()
                    );

            assertEquals(
                    0,
                    runningBalance.compareTo(
                            payment.getBalanceAfter()
                    )
            );

            assertEquals(
                    PaymentStatus.ACCEPTED,
                    payment.getStatus()
            );
        }

        List<LoanInstallment> installments =
                installmentRepository
                        .findByLoanLoanIdOrderByInstallmentNumberAsc(
                                data.loanId()
                        );

        BigDecimal scheduledTotal = BigDecimal.ZERO;

        BigDecimal installmentPaid = BigDecimal.ZERO;

        BigDecimal installmentOutstanding =
                BigDecimal.ZERO;

        for (LoanInstallment installment : installments) {

            BigDecimal due =
                    installment.getTotalDue();

            BigDecimal paid =
                    installment.getPaidAmount();

            assertTrue(paid.signum() >= 0);

            assertTrue(
                    paid.compareTo(due) <= 0
            );

            scheduledTotal =
                    scheduledTotal.add(due);

            installmentPaid =
                    installmentPaid.add(paid);

            installmentOutstanding =
                    installmentOutstanding.add(
                            due.subtract(paid)
                    );
        }

        assertEquals(
                0,
                data.initialBalance()
                        .compareTo(scheduledTotal)
        );

        assertMoney(
                expectedPaid,
                installmentPaid
        );

        assertMoney(
                expectedBalance,
                installmentOutstanding
        );

        // Every accepted payment must have
        // exactly one receipt.

        Long totalReceipts = em.createQuery(
                        """
                        SELECT COUNT(r) FROM Receipt r
                        WHERE r.payment.loan.loanId = :id
                        """,
                        Long.class
                )
                .setParameter("id", data.loanId())
                .getSingleResult();

        assertEquals(
                (long) expectedPaymentCount,
                totalReceipts.longValue()
        );
    }

    private String newTransactionId() {

        return "KAN133-" + UUID.randomUUID();
    }

    private void assertMoney(
            String expected,
            BigDecimal actual
    ) {

        assertNotNull(actual);

        assertEquals(
                0,
                new BigDecimal(expected)
                        .compareTo(actual),
                "Expected LKR " + expected
                        + " but received LKR " + actual
        );
    }
}