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
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class LoanService {

    private static final BigDecimal MAX_MONEY =
            new BigDecimal("9999999999.99");

    private static final BigDecimal MAX_INTEREST_RATE =
            new BigDecimal("999.99");

    private static final BigDecimal MIN_LOAN_AMOUNT =
            new BigDecimal("1.00");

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
    ) {

        User user = userRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        // Lock borrower to prevent duplicate applications.
        Borrower borrower = borrowerRepository
                .findByUserIdForUpdate(user.getUserId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Borrower profile not found"
                        )
                );

        if (borrower.getStatus()
                != BorrowerStatus.APPROVED) {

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

        // Validate loan amount before saving.
        BigDecimal requestedAmount = validateMoney(
                request.getRequestedAmount(),
                MIN_LOAN_AMOUNT,
                "Requested amount"
        );

        Loan loan = new Loan();

        loan.setLoanCode(
                "LN-" + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)
                        .toUpperCase()
        );

        loan.setBorrower(borrower);

        loan.setRequestedAmount(
                requestedAmount
        );

        loan.setPurpose(
                request.getPurpose().trim()
        );

        loan.setRepaymentMonths(
                request.getRepaymentMonths()
        );

        String preferred = request.getPreferredRepaymentPlanType();
        if (preferred == null || preferred.isBlank()) preferred = "MONTHLY_PRINCIPAL_ONLY";
        if (!"MONTHLY_PRINCIPAL_ONLY".equals(preferred) && !"DAILY_FIXED_TOTAL".equals(preferred))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unsupported repayment preference");
        loan.setPreferredRepaymentPlanType(preferred);
        if("DAILY_FIXED_TOTAL".equals(preferred) && request.getPreferredRepaymentDays()==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Preferred repayment days are required for daily plan");
        loan.setPreferredRepaymentDays("DAILY_FIXED_TOTAL".equals(preferred)?request.getPreferredRepaymentDays():null);
        loan.setBorrowerTermsDecision("PENDING");
        loan.setStatus(LoanStatus.PENDING);

        Loan savedLoan =
                loanRepository.save(loan);

        // Save guarantor information.
        Guarantor guarantor = new Guarantor();

        guarantor.setLoan(savedLoan);

        guarantor.setFullName(
                request.getGuarantorFullName().trim()
        );

        guarantor.setNic(
                request.getGuarantorNic()
                        .trim()
                        .toUpperCase()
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
    public List<LoanResponse> getMyLoans(
            String email
    ) {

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

                    Guarantor guarantor =
                            guarantorRepository
                                    .findByLoanLoanId(
                                            loan.getLoanId()
                                    )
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

                    Guarantor guarantor =
                            guarantorRepository
                                    .findByLoanLoanId(
                                            loan.getLoanId()
                                    )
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

        // Lock loan to prevent concurrent approval.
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

        // Validate approved amount.
        BigDecimal approvedAmount = validateMoney(
                request.getApprovedAmount(),
                MIN_LOAN_AMOUNT,
                "Approved amount"
        );

        if (approvedAmount.compareTo(
                loan.getRequestedAmount()
        ) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approved amount cannot exceed requested amount"
            );
        }

        String planType =
                request.getRepaymentPlanType();

        // Preserve legacy monthly loan behavior.
        if (planType == null || planType.isBlank()) {

            planType = "MONTHLY_PRINCIPAL_ONLY";
        }

        // ==============================================
        // DAILY FIXED TOTAL REPAYMENT
        // ==============================================

        if ("DAILY_FIXED_TOTAL".equals(planType)) {

            if (request.getTotalRepaymentAmount() == null
                    || request.getRepaymentDays() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Total repayment amount and repayment days are required"
                );
            }

            // Validate total repayment amount.
            BigDecimal totalRepayment = validateMoney(
                    request.getTotalRepaymentAmount(),
                    new BigDecimal("0.01"),
                    "Total repayment amount"
            );

            LoanRepaymentCalculator.LoanCalculation
                    calculation;

            try {

                LoanRepaymentCalculator calculator =
                        new LoanRepaymentCalculator();

                calculation = calculator.calculate(
                        approvedAmount,
                        totalRepayment,
                        request.getRepaymentDays()
                );

            } catch (
                    IllegalArgumentException |
                    ArithmeticException exception
            ) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        exception.getMessage()
                );
            }

            // Validate calculated interest rate against
            // the database DECIMAL(5,2) limit.
            BigDecimal interestRate =
                    validateInterestRate(
                            calculation.interestPercentage()
                    );

            // Update loan only after successful validation.
            loan.setApprovedAmount(
                    approvedAmount
            );

            loan.setRepaymentPlanType(
                    "DAILY_FIXED_TOTAL"
            );

            loan.setTotalRepaymentAmount(
                    totalRepayment
            );

            loan.setRepaymentDays(
                    request.getRepaymentDays()
            );

            loan.setInterestAmount(
                    calculation.interestAmount()
            );

            loan.setInterestRate(
                    interestRate
            );

        }

        // ==============================================
        // MONTHLY PRINCIPAL-ONLY REPAYMENT
        // ==============================================

        else if ("MONTHLY_PRINCIPAL_ONLY".equals(planType)) {

            if (request.getInterestRate() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Interest rate is required for monthly loans"
                );
            }

            BigDecimal interestRate =
                    validateInterestRate(
                            request.getInterestRate()
                    );
            Integer months = loan.getRepaymentMonths();

            if (months == null || months <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Repayment months must be greater than zero"
                );
            }

            BigDecimal minimumPrincipal =
                    BigDecimal.valueOf(months)
                            .movePointLeft(2);

            if (approvedAmount.compareTo(minimumPrincipal) < 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Loan amount is too small for the selected repayment months"
                );
            }

            loan.setApprovedAmount(
                    approvedAmount
            );

            loan.setRepaymentPlanType(
                    "MONTHLY_PRINCIPAL_ONLY"
            );

            loan.setInterestRate(
                    interestRate
            );

        } else {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported repayment plan type"
            );
        }

        // ==============================================
        // COMPLETE LOAN APPROVAL
        // ==============================================

        loan.setStatus(LoanStatus.APPROVED);

        loan.setReviewedAt(
                LocalDateTime.now()
        );

        loan.setReviewedBy(manager);

        loan.setRejectionReason(null);

        Loan savedLoan =
                loanRepository.save(loan);

        // Record successful loan approval.
        auditService.record(
                manager,
                AuditAction.LOAN_APPROVED,
                "LOAN",
                savedLoan.getLoanId(),
                savedLoan.getLoanCode(),
                "Loan approved for LKR "
                        + savedLoan.getApprovedAmount()
        );

        // Notify the borrower.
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

        Guarantor guarantor =
                guarantorRepository
                        .findByLoanLoanId(
                                savedLoan.getLoanId()
                        )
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

        // Lock loan during rejection.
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

        String rejectionReason =
                request.getReason().trim();

        loan.setStatus(
                LoanStatus.REJECTED
        );

        loan.setReviewedAt(
                LocalDateTime.now()
        );

        loan.setReviewedBy(manager);

        loan.setRejectionReason(
                rejectionReason
        );

        Loan savedLoan =
                loanRepository.save(loan);

        // Record successful loan rejection.
        auditService.record(
                manager,
                AuditAction.LOAN_REJECTED,
                "LOAN",
                savedLoan.getLoanId(),
                savedLoan.getLoanCode(),
                "Loan rejected. Reason: "
                        + rejectionReason
        );

        // Notify the borrower.
        notificationService.send(
                savedLoan.getBorrower().getUser(),
                NotificationType.LOAN_REJECTED,
                "Loan Rejected",
                "Your loan application "
                        + savedLoan.getLoanCode()
                        + " was rejected. Reason: "
                        + savedLoan.getRejectionReason()
        );

        Guarantor guarantor =
                guarantorRepository
                        .findByLoanLoanId(
                                savedLoan.getLoanId()
                        )
                        .orElse(null);

        return new LoanResponse(
                savedLoan,
                guarantor
        );
    }

    // =====================================================
    // DECIMAL VALIDATION
    // =====================================================

    private BigDecimal validateDecimal(
            BigDecimal value,
            BigDecimal minimum,
            BigDecimal maximum,
            String fieldName
    ) {

        if (value == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " is required"
            );
        }

        if (value.compareTo(minimum) < 0
                || value.compareTo(maximum) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName
                            + " is outside the supported range"
            );
        }

        try {

            // Never silently round monetary values.
            return value.setScale(
                    2,
                    RoundingMode.UNNECESSARY
            );

        } catch (ArithmeticException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName
                            + " must have at most two decimal places"
            );
        }
    }

    // =====================================================
    // MONEY VALIDATION
    // =====================================================

    private BigDecimal validateMoney(
            BigDecimal value,
            BigDecimal minimum,
            String fieldName
    ) {

        return validateDecimal(
                value,
                minimum,
                MAX_MONEY,
                fieldName
        );
    }

    // =====================================================
    // INTEREST RATE VALIDATION
    // =====================================================

    private BigDecimal validateInterestRate(
            BigDecimal value
    ) {

        return validateDecimal(
                value,
                BigDecimal.ZERO,
                MAX_INTEREST_RATE,
                "Interest rate"
        );
    }
}