package com.quickcash.service;

import com.quickcash.dto.InstallmentResponse;
import com.quickcash.dto.PaymentResponse;

import com.quickcash.entity.*;
import com.quickcash.repository.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ManagerBorrowerQueryService {

    private final BorrowerRepository borrowerRepository;
    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final PaymentRepository paymentRepository;

    public ManagerBorrowerQueryService(
            BorrowerRepository borrowerRepository,
            LoanRepository loanRepository,
            LoanInstallmentRepository installmentRepository,
            PaymentRepository paymentRepository
    ) {
        this.borrowerRepository = borrowerRepository;
        this.loanRepository = loanRepository;
        this.installmentRepository = installmentRepository;
        this.paymentRepository = paymentRepository;
    }

    // =====================================================
    // GET ALL BORROWERS WITH SEARCH AND FILTER
    // =====================================================

    public List<BorrowerSummary> getBorrowers(
            String query,
            String status
    ) {

        String search = query == null
                ? ""
                : query.trim().toLowerCase(Locale.ROOT);

        String filter = status == null
                ? "ALL"
                : status.trim().toUpperCase(Locale.ROOT);

        if (!Set.of(
                "ALL",
                "ACTIVE",
                "OVERDUE",
                "UNASSIGNED",
                "PENDING",
                "APPROVED",
                "REJECTED"
        ).contains(filter)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid borrower status filter"
            );
        }

        Map<Long, List<Loan>> activeLoans =
                loanRepository.findByStatus(LoanStatus.ACTIVE)
                        .stream()
                        .collect(Collectors.groupingBy(
                                loan -> loan.getBorrower()
                                        .getBorrowerId()
                        ));

        return borrowerRepository.findAll()
                .stream()
                .filter(borrower ->
                        matchesSearch(borrower, search)
                )
                .map(borrower -> buildSummary(
                        borrower,
                        activeLoans.getOrDefault(
                                borrower.getBorrowerId(),
                                List.of()
                        )
                ))
                .filter(summary ->
                        matchesStatus(summary, filter)
                )
                .sorted(Comparator.comparing(
                        BorrowerSummary::borrowerId
                ).reversed())
                .toList();
    }

    // =====================================================
    // GET SINGLE BORROWER PROFILE
    // =====================================================

    public BorrowerSummary getBorrower(Long borrowerId) {

        Borrower borrower = findBorrower(borrowerId);

        List<Loan> activeLoans =
                loanRepository
                        .findByBorrowerBorrowerId(borrowerId)
                        .stream()
                        .filter(loan ->
                                loan.getStatus() == LoanStatus.ACTIVE
                        )
                        .toList();

        return buildSummary(borrower, activeLoans);
    }

    // =====================================================
    // GET BORROWER LOANS
    // =====================================================

    public List<LoanSummary> getBorrowerLoans(Long borrowerId) {

        findBorrower(borrowerId);

        return loanRepository
                .findByBorrowerBorrowerId(borrowerId)
                .stream()
                .sorted(Comparator.comparing(
                        Loan::getLoanId
                ).reversed())
                .map(this::buildLoanSummary)
                .toList();
    }

    // =====================================================
    // GET BORROWER PAYMENT HISTORY
    // =====================================================

    public List<PaymentResponse> getBorrowerPayments(
            Long borrowerId
    ) {

        Borrower borrower = findBorrower(borrowerId);

        return paymentRepository
                .findByLoanBorrowerUserEmailOrderByPaymentDateDesc(
                        borrower.getUser().getEmail()
                )
                .stream()
                .map(PaymentResponse::new)
                .toList();
    }

    // =====================================================
    // BUILD BORROWER SUMMARY
    // =====================================================

    private BorrowerSummary buildSummary(
            Borrower borrower,
            List<Loan> activeLoans
    ) {

        User user = borrower.getUser();

        List<LoanSummary> loans = activeLoans.stream()
                .sorted(Comparator.comparing(
                        Loan::getLoanId
                ).reversed())
                .map(this::buildLoanSummary)
                .toList();

        LoanSummary primaryLoan = loans.isEmpty()
                ? null
                : loans.getFirst();

        BigDecimal outstanding = loans.stream()
                .map(LoanSummary::outstandingBalance)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long overdueCount = loans.stream()
                .mapToLong(LoanSummary::overdueInstallmentCount)
                .sum();

        boolean unassigned =
                borrower.getStatus() == BorrowerStatus.APPROVED
                        && loans.stream().noneMatch(
                        loan ->
                                loan.assignedCollectorUserId()
                                        != null
                );

        return new BorrowerSummary(
                borrower.getBorrowerId(),
                borrower.getBorrowerCode(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                borrower.getNic(),
                borrower.getAddress(),
                borrower.getStatus().name(),
                borrower.getCreatedAt(),
                !loans.isEmpty(),
                loans.size(),
                primaryLoan == null
                        ? null : primaryLoan.loanId(),
                primaryLoan == null
                        ? null : primaryLoan.loanCode(),
                primaryLoan == null
                        ? null : primaryLoan.assignedCollectorUserId(),
                primaryLoan == null
                        ? null : primaryLoan.assignedCollectorName(),
                outstanding,
                primaryLoan == null
                        ? null : primaryLoan.nextDueDate(),
                primaryLoan == null
                        ? null : primaryLoan.nextDueAmount(),
                overdueCount,
                unassigned
        );
    }

    // =====================================================
    // BUILD LOAN SUMMARY
    // =====================================================

    private LoanSummary buildLoanSummary(Loan loan) {

        LocalDate today = LocalDate.now();

        List<InstallmentResponse> installments =
                installmentRepository
                        .findByLoanLoanIdOrderByInstallmentNumberAsc(
                                loan.getLoanId()
                        )
                        .stream()
                        .map(installment ->
                                new InstallmentResponse(
                                        installment,
                                        today
                                )
                        )
                        .toList();

        InstallmentResponse nextDue = installments
                .stream()
                .filter(installment ->
                        installment.remainingAmount().signum() > 0
                )
                .min(Comparator.comparing(
                        InstallmentResponse::dueDate
                ))
                .orElse(null);

        long overdueCount = installments.stream()
                .filter(installment ->
                        installment.dueDate().isBefore(today)
                                && installment.remainingAmount()
                                .signum() > 0
                )
                .count();

        LocalDate finalDueDate = installments.stream()
                .map(InstallmentResponse::dueDate)
                .max(LocalDate::compareTo)
                .orElse(null);

        User collector = loan.getAssignedCollector();

        return new LoanSummary(
                loan.getLoanId(),
                loan.getLoanCode(),
                loan.getBorrower().getBorrowerId(),
                loan.getStatus().name(),
                loan.getRequestedAmount(),
                loan.getApprovedAmount(),
                loan.getOutstandingBalance(),
                loan.getInterestRate(),
                loan.getInterestAmount(),
                loan.getTotalRepaymentAmount(),
                loan.getRepaymentPlanType(),
                loan.getRepaymentMonths(),
                loan.getRepaymentDays(),
                loan.getPurpose(),
                loan.getApplicationDate(),
                collector == null ? null : collector.getUserId(),
                collector == null ? null : collector.getFullName(),
                nextDue == null ? null : nextDue.dueDate(),
                nextDue == null ? null : nextDue.remainingAmount(),
                finalDueDate,
                overdueCount
        );
    }

    // =====================================================
    // SEARCH AND FILTER HELPERS
    // =====================================================

    private boolean matchesSearch(
            Borrower borrower,
            String query
    ) {

        if (query.isEmpty()) {
            return true;
        }

        return contains(borrower.getBorrowerCode(), query)
                || contains(borrower.getNic(), query)
                || contains(borrower.getAddress(), query)
                || contains(
                borrower.getUser().getFullName(),
                query
        )
                || contains(
                borrower.getUser().getPhone(),
                query
        );
    }

    private boolean contains(String value, String query) {

        return value != null
                && value.toLowerCase(Locale.ROOT)
                .contains(query);
    }

    private boolean matchesStatus(
            BorrowerSummary borrower,
            String status
    ) {

        return switch (status) {

            case "ALL" -> true;

            case "ACTIVE" ->
                    borrower.hasActiveLoan();

            case "OVERDUE" ->
                    borrower.overdueInstallmentCount() > 0;

            case "UNASSIGNED" ->
                    borrower.unassigned();

            default ->
                    status.equals(borrower.status());
        };
    }

    private Borrower findBorrower(Long borrowerId) {

        return borrowerRepository.findById(borrowerId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Borrower not found"
                        )
                );
    }

    // =====================================================
    // RESPONSE DTOs
    // =====================================================

    public record BorrowerSummary(
            Long borrowerId,
            String borrowerCode,
            String fullName,
            String email,
            String phone,
            String nic,
            String address,
            String status,
            LocalDateTime createdAt,
            boolean hasActiveLoan,
            int activeLoanCount,
            Long activeLoanId,
            String activeLoanCode,
            Long assignedCollectorUserId,
            String assignedCollectorName,
            BigDecimal outstandingBalance,
            LocalDate nextDueDate,
            BigDecimal nextDueAmount,
            long overdueInstallmentCount,
            boolean unassigned
    ) {
    }

    public record LoanSummary(
            Long loanId,
            String loanCode,
            Long borrowerId,
            String status,
            BigDecimal requestedAmount,
            BigDecimal approvedAmount,
            BigDecimal outstandingBalance,
            BigDecimal interestRate,
            BigDecimal interestAmount,
            BigDecimal totalRepaymentAmount,
            String repaymentPlanType,
            Integer repaymentMonths,
            Integer repaymentDays,
            String purpose,
            LocalDateTime applicationDate,
            Long assignedCollectorUserId,
            String assignedCollectorName,
            LocalDate nextDueDate,
            BigDecimal nextDueAmount,
            LocalDate finalDueDate,
            long overdueInstallmentCount
    ) {
    }
}
