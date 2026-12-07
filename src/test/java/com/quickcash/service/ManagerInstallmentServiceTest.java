package com.quickcash.service;

import com.quickcash.repository.LoanRepository;
import com.quickcash.repository.LoanInstallmentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ManagerInstallmentServiceTest {

    private LoanRepository loanRepository;
    private LoanInstallmentRepository installmentRepository;
    private ManagerInstallmentService service;

    @BeforeEach
    void setUp() {
        loanRepository = mock(LoanRepository.class);

        installmentRepository =
                mock(LoanInstallmentRepository.class);

        service = new ManagerInstallmentService(
                loanRepository,
                installmentRepository
        );
    }

    @Test
    void shouldReturnEmptyScheduleForExistingLoan() {

        when(loanRepository.existsById(1L))
                .thenReturn(true);

        when(installmentRepository
                .findByLoanLoanIdOrderByInstallmentNumberAsc(1L))
                .thenReturn(List.of());

        assertTrue(service.getInstallments(1L).isEmpty());

        verify(installmentRepository)
                .findByLoanLoanIdOrderByInstallmentNumberAsc(1L);
    }

    @Test
    void shouldRejectInvalidLoanId() {

        when(loanRepository.existsById(999L))
                .thenReturn(false);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.getInstallments(999L)
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldNotReadInstallmentsForInvalidLoan() {

        when(loanRepository.existsById(999L))
                .thenReturn(false);

        assertThrows(
                ResponseStatusException.class,
                () -> service.getInstallments(999L)
        );

        verifyNoInteractions(installmentRepository);
    }

    @Test
    void shouldQueryCorrectLoanId() {

        when(loanRepository.existsById(4L))
                .thenReturn(true);

        when(installmentRepository
                .findByLoanLoanIdOrderByInstallmentNumberAsc(4L))
                .thenReturn(List.of());

        service.getInstallments(4L);

        verify(loanRepository).existsById(4L);

        verify(installmentRepository)
                .findByLoanLoanIdOrderByInstallmentNumberAsc(4L);
    }
}