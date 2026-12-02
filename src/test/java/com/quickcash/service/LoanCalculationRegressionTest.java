package com.quickcash.service;

import com.quickcash.entity.Loan;
import com.quickcash.entity.LoanInstallment;
import com.quickcash.repository.LoanInstallmentRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanCalculationRegressionTest {

    @Mock
    private LoanInstallmentRepository installmentRepository;

    @InjectMocks
    private InstallmentScheduleService scheduleService;

    @Captor
    private ArgumentCaptor<List<LoanInstallment>>
            installmentsCaptor;

    private static final LocalDate DISBURSEMENT_DATE =
            LocalDate.of(2026, 11, 1);

    private final LoanRepaymentCalculator calculator =
            new LoanRepaymentCalculator();

    // =============================================
    // TEST 1 - DAILY INSTALLMENT ROUNDING
    // =============================================

    @Test
    void dailySchedulePreservesExactFinancialTotals() {

        Loan loan = createDailyLoan(
                "10000.00",
                "12000.00",
                90
        );

        scheduleService.createDailySchedule(
                loan,
                DISBURSEMENT_DATE
        );

        verify(installmentRepository)
                .saveAll(installmentsCaptor.capture());

        List<LoanInstallment> installments =
                installmentsCaptor.getValue();

        assertEquals(90, installments.size());

        assertMoney(
                "133.33",
                installments.getFirst().getTotalDue()
        );

        assertMoney(
                "133.63",
                installments.getLast().getTotalDue()
        );

        BigDecimal totalPrincipal = installments.stream()
                .map(LoanInstallment::getPrincipalDue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalInterest = installments.stream()
                .map(LoanInstallment::getInterestDue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRepayment = installments.stream()
                .map(LoanInstallment::getTotalDue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertMoney("10000.00", totalPrincipal);
        assertMoney("2000.00", totalInterest);
        assertMoney("12000.00", totalRepayment);

        for (LoanInstallment installment : installments) {

            assertTrue(
                    installment.getTotalDue().signum() > 0
            );

            assertTrue(
                    installment.getPrincipalDue().signum() >= 0
            );

            assertTrue(
                    installment.getInterestDue().signum() >= 0
            );

            assertMoney(
                    "0.00",
                    installment.getPaidAmount()
            );
        }

        assertEquals(
                DISBURSEMENT_DATE.plusDays(1),
                installments.getFirst().getDueDate()
        );

        assertEquals(
                DISBURSEMENT_DATE.plusDays(90),
                installments.getLast().getDueDate()
        );
    }

    // =============================================
    // TEST 2 - MONTHLY INSTALLMENT ROUNDING
    // =============================================

    @Test
    void monthlySchedulePreservesExactPrincipal() {

        Loan loan = createMonthlyLoan(
                "1000.01",
                3
        );

        scheduleService.createMonthlySchedule(
                loan,
                DISBURSEMENT_DATE
        );

        verify(installmentRepository)
                .saveAll(installmentsCaptor.capture());

        List<LoanInstallment> installments =
                installmentsCaptor.getValue();

        assertEquals(3, installments.size());

        assertMoney(
                "333.33",
                installments.get(0).getPrincipalDue()
        );

        assertMoney(
                "333.33",
                installments.get(1).getPrincipalDue()
        );

        assertMoney(
                "333.35",
                installments.get(2).getPrincipalDue()
        );

        BigDecimal total = installments.stream()
                .map(LoanInstallment::getPrincipalDue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertMoney("1000.01", total);

        for (LoanInstallment installment : installments) {

            assertMoney(
                    "0.00",
                    installment.getInterestDue()
            );
        }

        assertEquals(
                DISBURSEMENT_DATE.plusMonths(1),
                installments.getFirst().getDueDate()
        );

        assertEquals(
                DISBURSEMENT_DATE.plusMonths(3),
                installments.getLast().getDueDate()
        );
    }

    // =============================================
    // TEST 3 - ZERO MONTHLY INSTALLMENT PREVENTION
    // =============================================

    @Test
    void zeroValueMonthlyInstallmentsAreRejected() {

        Loan loan = createMonthlyLoan(
                "1.00",
                101
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> scheduleService.createMonthlySchedule(
                        loan,
                        DISBURSEMENT_DATE
                )
        );

        verify(installmentRepository, never())
                .saveAll(any());
    }

    // =============================================
    // TEST 4 - INTEREST-FREE LOAN
    // =============================================

    @Test
    void interestFreeLoanCalculatesCorrectly() {

        var result = calculator.calculate(
                new BigDecimal("10000.00"),
                new BigDecimal("10000.00"),
                100
        );

        assertMoney(
                "0.00",
                result.interestAmount()
        );

        assertMoney(
                "0.00",
                result.interestPercentage()
        );

        assertMoney(
                "100.00",
                result.dailyInstallment()
        );

        assertMoney(
                "100.00",
                result.lastInstallment()
        );
    }

    // =============================================
    // TEST 5 - SINGLE DAY REPAYMENT
    // =============================================

    @Test
    void oneDayLoanIncludesEntireRepayment() {

        var result = calculator.calculate(
                new BigDecimal("1000.00"),
                new BigDecimal("1200.00"),
                1
        );

        assertMoney(
                "200.00",
                result.interestAmount()
        );

        assertMoney(
                "20.00",
                result.interestPercentage()
        );

        assertMoney(
                "1200.00",
                result.dailyInstallment()
        );

        assertMoney(
                "1200.00",
                result.lastInstallment()
        );
    }

    // =============================================
    // TEST 6 - INVALID TOTAL REPAYMENT
    // =============================================

    @Test
    void totalRepaymentBelowPrincipalIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        new BigDecimal("1000.00"),
                        new BigDecimal("999.99"),
                        30
                )
        );
    }

    // =============================================
    // TEST 7 - INVALID MONETARY PRECISION
    // =============================================

    @Test
    void fractionalCentLoanAmountIsRejected() {

        assertThrows(
                ArithmeticException.class,
                () -> calculator.calculate(
                        new BigDecimal("1000.123"),
                        new BigDecimal("1200.00"),
                        30
                )
        );
    }

    // =============================================
    // TEST 8 - PARTIAL PAYMENT AND FULL REPAYMENT
    // =============================================

    @Test
    void partialAndFinalPaymentsPreserveExactBalance() {

        Loan loan = createDailyLoan(
                "1000.00",
                "1200.02",
                7
        );

        scheduleService.createDailySchedule(
                loan,
                DISBURSEMENT_DATE
        );

        verify(installmentRepository)
                .saveAll(installmentsCaptor.capture());

        List<LoanInstallment> installments =
                installmentsCaptor.getValue();

        when(
                installmentRepository
                        .findByLoanLoanIdOrderByInstallmentNumberAsc(
                                loan.getLoanId()
                        )
        ).thenReturn(installments);

        InstallmentAllocationService allocationService =
                new InstallmentAllocationService(
                        installmentRepository
                );

        // First payment covers first installment
        // and part of the second installment.

        allocationService.allocatePayment(
                loan,
                new BigDecimal("200.00")
        );

        assertMoney(
                "171.43",
                installments.get(0).getPaidAmount()
        );

        assertMoney(
                "28.57",
                installments.get(1).getPaidAmount()
        );

        BigDecimal totalPaid = installments.stream()
                .map(LoanInstallment::getPaidAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertMoney("200.00", totalPaid);

        BigDecimal outstanding =
                calculateOutstanding(installments);

        assertMoney("1000.02", outstanding);

        // Pay the remaining outstanding amount.

        allocationService.allocatePayment(
                loan,
                new BigDecimal("1000.02")
        );

        for (LoanInstallment installment : installments) {

            assertEquals(
                    0,
                    installment.getTotalDue().compareTo(
                            installment.getPaidAmount()
                    )
            );
        }

        assertMoney(
                "0.00",
                calculateOutstanding(installments)
        );

        BigDecimal finalTotalPaid = installments.stream()
                .map(LoanInstallment::getPaidAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertMoney(
                "1200.02",
                finalTotalPaid
        );
    }

    // =============================================
    // HELPER METHODS
    // =============================================

    private Loan createDailyLoan(
            String principal,
            String totalRepayment,
            int days
    ) {

        Loan loan = new Loan();

        loan.setLoanId(100L);
        loan.setLoanCode("LN-KAN133-DAILY");

        loan.setRepaymentPlanType(
                "DAILY_FIXED_TOTAL"
        );

        loan.setApprovedAmount(
                new BigDecimal(principal)
        );

        loan.setTotalRepaymentAmount(
                new BigDecimal(totalRepayment)
        );

        loan.setRepaymentDays(days);

        loan.setInterestAmount(
                new BigDecimal(totalRepayment)
                        .subtract(
                                new BigDecimal(principal)
                        )
        );

        return loan;
    }

    private Loan createMonthlyLoan(
            String principal,
            int months
    ) {

        Loan loan = new Loan();

        loan.setLoanId(200L);

        loan.setLoanCode(
                "LN-KAN133-MONTHLY"
        );

        loan.setRepaymentPlanType(
                "MONTHLY_PRINCIPAL_ONLY"
        );

        loan.setApprovedAmount(
                new BigDecimal(principal)
        );

        loan.setRepaymentMonths(months);

        return loan;
    }

    private BigDecimal calculateOutstanding(
            List<LoanInstallment> installments
    ) {

        return installments.stream()
                .map(installment ->
                        installment.getTotalDue()
                                .subtract(
                                        installment.getPaidAmount()
                                )
                )
                .reduce(
                        BigDecimal.ZERO,
                        BigDecimal::add
                );
    }

    private void assertMoney(
            String expected,
            BigDecimal actual
    ) {

        assertNotNull(actual);

        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual),
                "Expected LKR " + expected
                        + " but received LKR " + actual
        );
    }
}