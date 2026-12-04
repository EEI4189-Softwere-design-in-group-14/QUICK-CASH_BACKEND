package com.quickcash.service;

import com.quickcash.dto.*;
import com.quickcash.entity.*;
import com.quickcash.repository.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BorrowerLoanApprovalServiceTest {

    private BorrowerRepository borrowerRepository;
    private UserRepository userRepository;
    private LoanRepository loanRepository;
    private GuarantorRepository guarantorRepository;

    private AuditService auditService;
    private NotificationService notificationService;

    private BorrowerService borrowerService;
    private LoanService loanService;

    private User borrowerUser;
    private User manager;
    private Borrower borrower;
    private Loan loan;

    private static final Long BORROWER_ID = 10L;
    private static final Long USER_ID = 20L;
    private static final Long LOAN_ID = 30L;

    private static final String BORROWER_EMAIL =
            "borrower@example.com";

    private static final String MANAGER_EMAIL =
            "manager@example.com";

    @BeforeEach
    void setUp() {

        borrowerRepository = mock(BorrowerRepository.class);
        userRepository = mock(UserRepository.class);
        loanRepository = mock(LoanRepository.class);
        guarantorRepository = mock(GuarantorRepository.class);

        auditService = mock(AuditService.class);
        notificationService = mock(NotificationService.class);

        borrowerService = new BorrowerService(
                borrowerRepository,
                userRepository
        );

        loanService = new LoanService(
                loanRepository,
                guarantorRepository,
                borrowerRepository,
                userRepository,
                auditService,
                notificationService
        );

        borrowerUser = new User();
        borrowerUser.setUserId(USER_ID);
        borrowerUser.setFullName("Test Borrower");
        borrowerUser.setEmail(BORROWER_EMAIL);
        borrowerUser.setRole(Role.BORROWER);
        borrowerUser.setStatus(UserStatus.PENDING);

        borrower = new Borrower();
        borrower.setBorrowerId(BORROWER_ID);
        borrower.setBorrowerCode("BR-TEST-001");
        borrower.setUser(borrowerUser);
        borrower.setStatus(BorrowerStatus.PENDING);

        manager = new User();
        manager.setUserId(40L);
        manager.setFullName("Test Manager");
        manager.setEmail(MANAGER_EMAIL);
        manager.setRole(Role.MANAGER);
        manager.setStatus(UserStatus.ACTIVE);

        loan = new Loan();
        loan.setLoanId(LOAN_ID);
        loan.setLoanCode("LN-TEST-001");
        loan.setBorrower(borrower);
        loan.setRequestedAmount(
                new BigDecimal("10000.00")
        );
        loan.setRepaymentMonths(3);
        loan.setPurpose("Business");
        loan.setStatus(LoanStatus.PENDING);
    }

    // ==============================================
    // BORROWER VERIFICATION TESTS
    // ==============================================

    @Test
    void pendingBorrowersAreReturned() {

        when(borrowerRepository.findByStatus(
                BorrowerStatus.PENDING
        )).thenReturn(List.of(borrower));

        List<BorrowerResponse> response =
                borrowerService.getPendingBorrowers();

        assertEquals(1, response.size());
        assertEquals(
                "PENDING",
                response.getFirst().getStatus()
        );
    }

    @Test
    void pendingBorrowerCanBeApproved() {

        when(borrowerRepository.findByIdForUpdate(
                BORROWER_ID
        )).thenReturn(Optional.of(borrower));

        BorrowerResponse response =
                borrowerService.approveBorrower(BORROWER_ID);

        assertEquals(
                BorrowerStatus.APPROVED,
                borrower.getStatus()
        );

        assertEquals(
                UserStatus.ACTIVE,
                borrowerUser.getStatus()
        );

        assertEquals("APPROVED", response.getStatus());

        verify(userRepository).save(borrowerUser);
        verify(borrowerRepository).save(borrower);
        verify(borrowerRepository)
                .findByIdForUpdate(BORROWER_ID);
    }

    @Test
    void pendingBorrowerCanBeRejected() {

        when(borrowerRepository.findByIdForUpdate(
                BORROWER_ID
        )).thenReturn(Optional.of(borrower));

        BorrowerResponse response =
                borrowerService.rejectBorrower(BORROWER_ID);

        assertEquals(
                BorrowerStatus.REJECTED,
                borrower.getStatus()
        );

        assertEquals(
                UserStatus.REJECTED,
                borrowerUser.getStatus()
        );

        assertEquals("REJECTED", response.getStatus());

        verify(userRepository).save(borrowerUser);
        verify(borrowerRepository).save(borrower);
    }

    @Test
    void duplicateBorrowerApprovalIsRejected() {

        borrower.setStatus(BorrowerStatus.APPROVED);
        borrowerUser.setStatus(UserStatus.ACTIVE);

        when(borrowerRepository.findByIdForUpdate(
                BORROWER_ID
        )).thenReturn(Optional.of(borrower));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> borrowerService.approveBorrower(
                        BORROWER_ID
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(borrowerRepository, never()).save(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void rejectedBorrowerCannotBeApprovedAgain() {

        borrower.setStatus(BorrowerStatus.REJECTED);
        borrowerUser.setStatus(UserStatus.REJECTED);

        when(borrowerRepository.findByIdForUpdate(
                BORROWER_ID
        )).thenReturn(Optional.of(borrower));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> borrowerService.approveBorrower(
                        BORROWER_ID
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(borrowerRepository, never()).save(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void missingBorrowerReturnsNotFound() {

        when(borrowerRepository.findByIdForUpdate(
                BORROWER_ID
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> borrowerService.approveBorrower(
                        BORROWER_ID
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    // ==============================================
    // LOAN APPLICATION TESTS
    // ==============================================

    @Test
    void unapprovedBorrowerCannotApplyForLoan() {

        when(userRepository.findByEmail(BORROWER_EMAIL))
                .thenReturn(Optional.of(borrowerUser));

        when(borrowerRepository.findByUserIdForUpdate(
                USER_ID
        )).thenReturn(Optional.of(borrower));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.applyForLoan(
                        BORROWER_EMAIL,
                        new LoanApplicationRequest()
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verify(loanRepository, never()).save(any());
        verify(guarantorRepository, never()).save(any());
    }

    @Test
    void borrowerWithOpenLoanCannotApplyAgain() {

        borrower.setStatus(BorrowerStatus.APPROVED);
        borrowerUser.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmail(BORROWER_EMAIL))
                .thenReturn(Optional.of(borrowerUser));

        when(borrowerRepository.findByUserIdForUpdate(
                USER_ID
        )).thenReturn(Optional.of(borrower));

        when(
                loanRepository
                        .existsByBorrowerBorrowerIdAndStatusIn(
                                BORROWER_ID,
                                Set.of(
                                        LoanStatus.PENDING,
                                        LoanStatus.APPROVED,
                                        LoanStatus.ACTIVE
                                )
                        )
        ).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.applyForLoan(
                        BORROWER_EMAIL,
                        new LoanApplicationRequest()
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(loanRepository, never()).save(any());
        verify(guarantorRepository, never()).save(any());
    }

    // ==============================================
    // LOAN APPROVAL TESTS
    // ==============================================

    @Test
    void pendingLoanCanBeApproved() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        LoanResponse response = loanService.approveLoan(
                LOAN_ID,
                MANAGER_EMAIL,
                request
        );

        assertEquals("APPROVED", response.getStatus());

        assertEquals(
                LoanStatus.APPROVED,
                loan.getStatus()
        );

        assertEquals(
                new BigDecimal("8000.00"),
                loan.getApprovedAmount()
        );

        assertEquals(manager, loan.getReviewedBy());
        assertNotNull(loan.getReviewedAt());

        verify(loanRepository).save(loan);

        verify(auditService).record(
                eq(manager),
                eq(AuditAction.LOAN_APPROVED),
                eq("LOAN"),
                eq(LOAN_ID),
                eq(loan.getLoanCode()),
                anyString()
        );

        verify(notificationService).send(
                eq(borrowerUser),
                eq(NotificationType.LOAN_APPROVED),
                anyString(),
                anyString()
        );
    }

    @Test
    void approvedAmountCannotExceedRequestedAmount() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setApprovedAmount(
                new BigDecimal("15000.00")
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.approveLoan(
                        LOAN_ID,
                        MANAGER_EMAIL,
                        request
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(
                LoanStatus.PENDING,
                loan.getStatus()
        );

        verify(loanRepository, never()).save(any());

        verifyNoInteractions(
                auditService,
                notificationService
        );
    }

    @Test
    void duplicateLoanApprovalIsRejected() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        loanService.approveLoan(
                LOAN_ID,
                MANAGER_EMAIL,
                request
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.approveLoan(
                        LOAN_ID,
                        MANAGER_EMAIL,
                        request
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(loanRepository, times(1)).save(loan);

        verify(auditService, times(1)).record(
                eq(manager),
                eq(AuditAction.LOAN_APPROVED),
                eq("LOAN"),
                eq(LOAN_ID),
                eq(loan.getLoanCode()),
                anyString()
        );

        verify(notificationService, times(1)).send(
                eq(borrowerUser),
                eq(NotificationType.LOAN_APPROVED),
                anyString(),
                anyString()
        );
    }

    @Test
    void pendingLoanCanBeRejected() {

        preparePendingLoan();

        LoanRejectionRequest request =
                new LoanRejectionRequest();

        request.setReason("Insufficient documents");

        LoanResponse response = loanService.rejectLoan(
                LOAN_ID,
                MANAGER_EMAIL,
                request
        );

        assertEquals("REJECTED", response.getStatus());

        assertEquals(
                LoanStatus.REJECTED,
                loan.getStatus()
        );

        assertEquals(
                "Insufficient documents",
                loan.getRejectionReason()
        );

        assertEquals(manager, loan.getReviewedBy());
        assertNotNull(loan.getReviewedAt());

        verify(loanRepository).save(loan);

        verify(auditService).record(
                eq(manager),
                eq(AuditAction.LOAN_REJECTED),
                eq("LOAN"),
                eq(LOAN_ID),
                eq(loan.getLoanCode()),
                anyString()
        );

        verify(notificationService).send(
                eq(borrowerUser),
                eq(NotificationType.LOAN_REJECTED),
                anyString(),
                anyString()
        );
    }

    @Test
    void approvedLoanCannotBeRejected() {

        loan.setStatus(LoanStatus.APPROVED);

        when(loanRepository.findByIdForUpdate(LOAN_ID))
                .thenReturn(Optional.of(loan));

        LoanRejectionRequest request =
                new LoanRejectionRequest();

        request.setReason("Test rejection");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.rejectLoan(
                        LOAN_ID,
                        MANAGER_EMAIL,
                        request
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(loanRepository, never()).save(any());

        verifyNoInteractions(
                auditService,
                notificationService
        );
    }

    @Test
    void rejectedLoanCannotBeApproved() {

        loan.setStatus(LoanStatus.REJECTED);

        when(loanRepository.findByIdForUpdate(LOAN_ID))
                .thenReturn(Optional.of(loan));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.approveLoan(
                        LOAN_ID,
                        MANAGER_EMAIL,
                        createApprovalRequest()
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(loanRepository, never()).save(any());
    }

    @Test
    void missingLoanReturnsNotFound() {

        when(loanRepository.findByIdForUpdate(LOAN_ID))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.approveLoan(
                        LOAN_ID,
                        MANAGER_EMAIL,
                        createApprovalRequest()
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    // ==============================================
    // HELPER METHODS
    // ==============================================

    private void preparePendingLoan() {

        borrower.setStatus(BorrowerStatus.APPROVED);
        borrowerUser.setStatus(UserStatus.ACTIVE);

        when(loanRepository.findByIdForUpdate(LOAN_ID))
                .thenReturn(Optional.of(loan));

        when(userRepository.findByEmail(MANAGER_EMAIL))
                .thenReturn(Optional.of(manager));

        when(loanRepository.save(any(Loan.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0)
                );

        when(guarantorRepository.findByLoanLoanId(LOAN_ID))
                .thenReturn(Optional.empty());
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
    @Test
    void fractionalRequestedAmountIsRejected() {

        borrower.setStatus(BorrowerStatus.APPROVED);
        borrowerUser.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmail(BORROWER_EMAIL))
                .thenReturn(Optional.of(borrowerUser));

        when(borrowerRepository.findByUserIdForUpdate(
                USER_ID
        )).thenReturn(Optional.of(borrower));

        LoanApplicationRequest request =
                new LoanApplicationRequest();

        request.setRequestedAmount(
                new BigDecimal("10000.123")
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.applyForLoan(
                        BORROWER_EMAIL,
                        request
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(loanRepository, never()).save(any());
        verify(guarantorRepository, never()).save(any());
    }

    @Test
    void fractionalApprovedAmountIsRejected() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setApprovedAmount(
                new BigDecimal("8000.123")
        );

        assertInvalidApproval(request);
    }

    @Test
    void fractionalInterestRateIsRejected() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setInterestRate(
                new BigDecimal("5.123")
        );

        assertInvalidApproval(request);
    }

    @Test
    void interestRateExceedingDatabaseLimitIsRejected() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setInterestRate(
                new BigDecimal("1000.00")
        );

        assertInvalidApproval(request);
    }

    @Test
    void fractionalTotalRepaymentIsRejected() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setRepaymentPlanType(
                "DAILY_FIXED_TOTAL"
        );

        request.setTotalRepaymentAmount(
                new BigDecimal("9600.123")
        );

        request.setRepaymentDays(90);

        assertInvalidApproval(request);
    }

    @Test
    void calculatedInterestRateOverflowIsRejected() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setApprovedAmount(
                new BigDecimal("100.00")
        );

        request.setRepaymentPlanType(
                "DAILY_FIXED_TOTAL"
        );

        request.setTotalRepaymentAmount(
                new BigDecimal("1100.00")
        );

        request.setRepaymentDays(30);

        assertInvalidApproval(request);
    }

    @Test
    void validDailyLoanCalculatesInterestCorrectly() {

        preparePendingLoan();

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setRepaymentPlanType(
                "DAILY_FIXED_TOTAL"
        );

        request.setTotalRepaymentAmount(
                new BigDecimal("9600.00")
        );

        request.setRepaymentDays(90);

        LoanResponse response = loanService.approveLoan(
                LOAN_ID,
                MANAGER_EMAIL,
                request
        );

        assertEquals("APPROVED", response.getStatus());

        assertEquals(
                new BigDecimal("8000.00"),
                loan.getApprovedAmount()
        );

        assertEquals(
                new BigDecimal("1600.00"),
                loan.getInterestAmount()
        );

        assertEquals(
                new BigDecimal("20.00"),
                loan.getInterestRate()
        );

        assertEquals(
                new BigDecimal("9600.00"),
                loan.getTotalRepaymentAmount()
        );

        assertEquals(90, loan.getRepaymentDays());

        verify(loanRepository).save(loan);
    }

    private void assertInvalidApproval(
            LoanApprovalRequest request
    ) {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> loanService.approveLoan(
                        LOAN_ID,
                        MANAGER_EMAIL,
                        request
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(
                LoanStatus.PENDING,
                loan.getStatus()
        );

        verify(loanRepository, never()).save(any());

        verifyNoInteractions(
                auditService,
                notificationService
        );
    }
    @Test
    void monthlyLoanWithZeroInstallmentsIsRejected() {

        preparePendingLoan();

        loan.setRepaymentMonths(101);

        LoanApprovalRequest request =
                createApprovalRequest();

        request.setApprovedAmount(
                new BigDecimal("1.00")
        );

        assertInvalidApproval(request);
    }
}