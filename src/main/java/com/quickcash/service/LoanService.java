
package com.quickcash.service;

import com.quickcash.dto.LoanApplicationRequest;
import com.quickcash.dto.LoanApprovalRequest;
import com.quickcash.dto.LoanRejectionRequest;
import com.quickcash.dto.LoanResponse;

import com.quickcash.entity.*;

import com.quickcash.repository.BorrowerRepository;
import com.quickcash.repository.GuarantorRepository;
import com.quickcash.repository.LoanRepository;
import com.quickcash.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.quickcash.entity.NotificationType;
import org.springframework.transaction.annotation.Isolation;


@Service
public class LoanService {

    private final LoanRepository loanRepository;
    private final GuarantorRepository guarantorRepository;
    private final BorrowerRepository borrowerRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public LoanService(
            LoanRepository loanRepository,
            GuarantorRepository guarantorRepository,
            BorrowerRepository borrowerRepository,
            UserRepository userRepository,
            AuditService auditService,
            NotificationService notificationService
    ) {
        this.loanRepository = loanRepository;
        this.guarantorRepository = guarantorRepository;
        this.borrowerRepository = borrowerRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    // =====================================================
    // APPLY FOR A LOAN
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoanResponse applyForLoan(
            String email,
            LoanApplicationRequest request
    )  {

        User user = userRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        Borrower borrower = borrowerRepository
                .findByUserIdForUpdate(user.getUserId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Borrower profile not found"
                        )
                );

        if (borrower.getStatus() != BorrowerStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Borrower must be approved before applying for a loan"
            );
        }

        Set<LoanStatus> openStatuses = Set.of(
                LoanStatus.PENDING,
                LoanStatus.APPROVED,
                LoanStatus.ACTIVE
        );

        boolean existingLoan = loanRepository
                .existsByBorrowerBorrowerIdAndStatusIn(
                        borrower.getBorrowerId(),
                        openStatuses
                );

        if (existingLoan) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Borrower already has an open loan or loan application"
            );
        }

        Loan loan = new Loan();

        loan.setLoanCode(
                "LN-" + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)
                        .toUpperCase()
        );

        loan.setBorrower(borrower);
        loan.setRequestedAmount(request.getRequestedAmount());
        loan.setPurpose(request.getPurpose().trim());
        loan.setRepaymentMonths(request.getRepaymentMonths());
        loan.setStatus(LoanStatus.PENDING);

        Loan savedLoan = loanRepository.save(loan);

        Guarantor guarantor = new Guarantor();

        guarantor.setLoan(savedLoan);
        guarantor.setFullName(
                request.getGuarantorFullName().trim()
        );
        guarantor.setNic(
                request.getGuarantorNic().trim().toUpperCase()
        );
        guarantor.setPhone(
                request.getGuarantorPhone().trim()
        );
        guarantor.setAddress(
                request.getGuarantorAddress().trim()
        );
        guarantor.setOccupation(
                request.getGuarantorOccupation()
        );

        Guarantor savedGuarantor =
                guarantorRepository.save(guarantor);

        return new LoanResponse(
                savedLoan,
                savedGuarantor
        );
    }

    // =====================================================
    // GET MY LOANS
    // =====================================================

    @Transactional(readOnly = true)
    public List<LoanResponse> getMyLoans(String email) {

        User user = userRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        Borrower borrower = borrowerRepository
                .findByUserUserId(user.getUserId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Borrower profile not found"
                        )
                );

        return loanRepository
                .findByBorrowerBorrowerId(
                        borrower.getBorrowerId()
                )
                .stream()
                .map(loan -> {

                    Guarantor guarantor = guarantorRepository
                            .findByLoanLoanId(loan.getLoanId())
                            .orElse(null);

                    return new LoanResponse(
                            loan,
                            guarantor
                    );
                })
                .toList();
    }

    // =====================================================
    // GET PENDING LOANS
    // =====================================================

    @Transactional(readOnly = true)
    public List<LoanResponse> getPendingLoans() {

        return loanRepository
                .findByStatus(LoanStatus.PENDING)
                .stream()
                .map(loan -> {

                    Guarantor guarantor = guarantorRepository
                            .findByLoanLoanId(loan.getLoanId())
                            .orElse(null);

                    return new LoanResponse(
                            loan,
                            guarantor
                    );
                })
                .toList();
    }

    // =====================================================
    // APPROVE A LOAN
    // =====================================================

    @Transactional
    public LoanResponse approveLoan(
            Long loanId,
            String managerEmail,
            LoanApprovalRequest request
    ) {

        Loan loan = loanRepository
                .findByIdForUpdate(loanId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Loan not found"
                        )
                );

        if (loan.getStatus() != LoanStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending loans can be approved"
            );
        }

        User manager = userRepository
                .findByEmail(managerEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Manager not found"
                        )
                );

        BigDecimal approvedAmount =
                request.getApprovedAmount();

        if (approvedAmount.compareTo(
                loan.getRequestedAmount()
        ) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approved amount cannot exceed requested amount"
            );
        }

        loan.setApprovedAmount(approvedAmount);

        String planType = request.getRepaymentPlanType();

        if (planType == null || planType.isBlank()) {
            planType = "MONTHLY_PRINCIPAL_ONLY";
        }

        if ("DAILY_FIXED_TOTAL".equals(planType)) {

            if (request.getTotalRepaymentAmount() == null
                    || request.getRepaymentDays() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Total repayment amount and repayment days are required"
                );
            }

            LoanRepaymentCalculator.LoanCalculation calculation;

            try {
                LoanRepaymentCalculator calculator =
                        new LoanRepaymentCalculator();

                calculation = calculator.calculate(
                        approvedAmount,
                        request.getTotalRepaymentAmount(),
                        request.getRepaymentDays()
                );

            } catch (IllegalArgumentException | ArithmeticException e) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        e.getMessage()
                );
            }

            loan.setRepaymentPlanType("DAILY_FIXED_TOTAL");

            loan.setTotalRepaymentAmount(
                    request.getTotalRepaymentAmount().setScale(2)
            );

            loan.setRepaymentDays(request.getRepaymentDays());

            loan.setInterestAmount(calculation.interestAmount());

            loan.setInterestRate(calculation.interestPercentage());

        } else if ("MONTHLY_PRINCIPAL_ONLY".equals(planType)) {

            if (request.getInterestRate() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Interest rate is required for monthly loans"
                );
            }

            loan.setRepaymentPlanType("MONTHLY_PRINCIPAL_ONLY");
            loan.setInterestRate(request.getInterestRate());

        } else {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported repayment plan type"
            );
        }

        loan.setStatus(LoanStatus.APPROVED);
        loan.setReviewedAt(LocalDateTime.now());
        loan.setReviewedBy(manager);
        loan.setRejectionReason(null);

        Loan savedLoan = loanRepository.save(loan);

        // Record successful loan approval in the audit trail.
        auditService.record(
                manager,
                AuditAction.LOAN_APPROVED,
                "LOAN",
                savedLoan.getLoanId(),
                savedLoan.getLoanCode(),
                "Loan approved for LKR "
                        + savedLoan.getApprovedAmount()
        );

        notificationService.send(
                savedLoan.getBorrower().getUser(),
                NotificationType.LOAN_APPROVED,
                "Loan Approved",
                "Congratulations! Your loan "
                        + savedLoan.getLoanCode()
                        + " has been approved for LKR "
                        + savedLoan.getApprovedAmount()
                        + ". Awaiting disbursement."
        );

        Guarantor guarantor = guarantorRepository
                .findByLoanLoanId(savedLoan.getLoanId())
                .orElse(null);

        return new LoanResponse(
                savedLoan,
                guarantor
        );
    }

    // =====================================================
    // REJECT A LOAN
    // =====================================================

    @Transactional
    public LoanResponse rejectLoan(
            Long loanId,
            String managerEmail,
            LoanRejectionRequest request
    ) {

        Loan loan = loanRepository
                .findByIdForUpdate(loanId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Loan not found"
                        )
                );

        if (loan.getStatus() != LoanStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending loans can be rejected"
            );
        }

        User manager = userRepository
                .findByEmail(managerEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Manager not found"
                        )
                );

        String rejectionReason = request.getReason().trim();

        loan.setStatus(LoanStatus.REJECTED);
        loan.setReviewedAt(LocalDateTime.now());
        loan.setReviewedBy(manager);
        loan.setRejectionReason(rejectionReason);

        Loan savedLoan = loanRepository.save(loan);

        // Record successful loan rejection in the audit trail.
        auditService.record(
                manager,
                AuditAction.LOAN_REJECTED,
                "LOAN",
                savedLoan.getLoanId(),
                savedLoan.getLoanCode(),
                "Loan rejected. Reason: "
                        + rejectionReason
        );

        notificationService.send(
                savedLoan.getBorrower().getUser(),
                NotificationType.LOAN_REJECTED,
                "Loan Rejected",
                "Your loan application "
                        + savedLoan.getLoanCode()
                        + " was rejected. Reason: "
                        + savedLoan.getRejectionReason()
        );

        Guarantor guarantor = guarantorRepository
                .findByLoanLoanId(savedLoan.getLoanId())
                .orElse(null);

        return new LoanResponse(
                savedLoan,
                guarantor
        );
    }
}
