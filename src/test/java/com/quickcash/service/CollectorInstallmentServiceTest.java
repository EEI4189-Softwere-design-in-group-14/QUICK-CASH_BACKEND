package com.quickcash.service;

import com.quickcash.dto.InstallmentResponse;
import com.quickcash.entity.*;
import com.quickcash.repository.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CollectorInstallmentServiceTest {

    private static final String EMAIL = "collector@test.com";
    private static final Long LOAN_ID = 10L;

    @Mock
    private CollectorAssignmentService assignmentService;

    @Mock
    private LoanInstallmentRepository installmentRepository;

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private CollectorInstallmentService service;

    @BeforeEach
    void setUp() {
        service = new CollectorInstallmentService(
                assignmentService,
                installmentRepository
        );
    }

    private LoanInstallment installment(
            int number,
            LocalDate dueDate,
            String paidAmount
    ) {
        LoanInstallment item = new LoanInstallment();

        item.setInstallmentNumber(number);
        item.setDueDate(dueDate);
        item.setPrincipalDue(new BigDecimal("100.00"));
        item.setInterestDue(new BigDecimal("20.00"));
        item.setPaidAmount(new BigDecimal(paidAmount));

        return item;
    }

    private User collector(Long id, UserStatus status) {
        User user = new User();

        user.setUserId(id);
        user.setEmail(EMAIL);
        user.setRole(Role.COLLECTOR);
        user.setStatus(status);

        return user;
    }

    private CollectorInstallmentService realAuthorizationService() {

        CollectorAssignmentService authorization =
                new CollectorAssignmentService(
                        loanRepository,
                        userRepository,
                        auditService
                );

        return new CollectorInstallmentService(
                authorization,
                installmentRepository
        );
    }

    @Test
    void returnsFullScheduleIncludingFutureInstallments() {

        LocalDate today = LocalDate.now(
                ZoneId.of("Asia/Colombo")
        );

        when(installmentRepository
                .findByLoanLoanIdOrderByInstallmentNumberAsc(LOAN_ID))
                .thenReturn(List.of(
                        installment(1, today.minusDays(5), "120.00"),
                        installment(2, today.minusDays(1), "20.00"),
                        installment(3, today.plusDays(30), "0.00")
                ));

        List<InstallmentResponse> result =
                service.getInstallments(LOAN_ID, EMAIL);

        assertEquals(3, result.size());

        assertEquals("PAID", result.get(0).status());
        assertEquals("OVERDUE", result.get(1).status());
        assertEquals("UPCOMING", result.get(2).status());

        assertEquals(
                new BigDecimal("100.00"),
                result.get(1).remainingAmount()
        );

        verify(assignmentService)
                .getMyAssignedLoan(LOAN_ID, EMAIL);
    }

    @Test
    void emptyScheduleReturnsEmptyList() {

        when(installmentRepository
                .findByLoanLoanIdOrderByInstallmentNumberAsc(LOAN_ID))
                .thenReturn(List.of());

        assertTrue(
                service.getInstallments(LOAN_ID, EMAIL).isEmpty()
        );
    }

    @Test
    void anotherCollectorsLoanIsRejected() {

        User collectorA = collector(5L, UserStatus.ACTIVE);
        User collectorB = collector(6L, UserStatus.ACTIVE);

        Loan loan = new Loan();
        loan.setLoanId(LOAN_ID);
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setAssignedCollector(collectorB);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(collectorA));

        when(loanRepository.findById(LOAN_ID))
                .thenReturn(Optional.of(loan));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> realAuthorizationService()
                        .getInstallments(LOAN_ID, EMAIL)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());

        verifyNoInteractions(installmentRepository);
    }

    @Test
    void nonexistentLoanIsRejected() {

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(
                        collector(5L, UserStatus.ACTIVE)
                ));

        when(loanRepository.findById(LOAN_ID))
                .thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> realAuthorizationService()
                        .getInstallments(LOAN_ID, EMAIL)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());

        verifyNoInteractions(installmentRepository);
    }

    @Test
    void suspendedCollectorIsRejected() {

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(
                        collector(5L, UserStatus.SUSPENDED)
                ));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> realAuthorizationService()
                        .getInstallments(LOAN_ID, EMAIL)
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());

        verifyNoInteractions(
                loanRepository,
                installmentRepository
        );
    }

    @Test
    void unassignedLoanIsRejected() {

        Loan loan = new Loan();
        loan.setLoanId(LOAN_ID);
        loan.setStatus(LoanStatus.ACTIVE);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(
                        collector(5L, UserStatus.ACTIVE)
                ));

        when(loanRepository.findById(LOAN_ID))
                .thenReturn(Optional.of(loan));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> realAuthorizationService()
                        .getInstallments(LOAN_ID, EMAIL)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());

        verifyNoInteractions(installmentRepository);
    }
}