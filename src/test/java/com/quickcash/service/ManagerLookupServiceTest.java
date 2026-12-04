package com.quickcash.service;

import com.quickcash.entity.Borrower;
import com.quickcash.entity.Loan;
import com.quickcash.entity.LoanStatus;
import com.quickcash.repository.LoanRepository;
import com.quickcash.repository.UserRepository;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ManagerLookupServiceTest {

    @Test
    void approvedLoansReturnCorrectDetails() {

        LoanRepository loanRepository =
                mock(LoanRepository.class);

        UserRepository userRepository =
                mock(UserRepository.class);

        ManagerLookupService service =
                new ManagerLookupService(
                        loanRepository,
                        userRepository
                );

        Borrower borrower = mock(Borrower.class);

        when(borrower.getBorrowerCode())
                .thenReturn("BR-001");

        Loan loan = mock(Loan.class);

        when(loan.getLoanId()).thenReturn(1L);
        when(loan.getLoanCode()).thenReturn("LN-001");
        when(loan.getBorrower()).thenReturn(borrower);
        when(loan.getStatus()).thenReturn(LoanStatus.APPROVED);

        when(loan.getApprovedAmount())
                .thenReturn(new BigDecimal("50000.00"));

        Loan invalidLoan = mock(Loan.class);

        when(invalidLoan.getApprovedAmount())
                .thenReturn(BigDecimal.ZERO);

        when(loanRepository.findByStatus(LoanStatus.APPROVED))
                .thenReturn(List.of(loan, invalidLoan));

        var result = service.getApprovedLoans();

        assertEquals(1, result.size());

        var approvedLoan = result.get(0);

        assertEquals(1L, approvedLoan.loanId());
        assertEquals("LN-001", approvedLoan.loanCode());
        assertEquals("BR-001", approvedLoan.borrowerCode());
        assertEquals("APPROVED", approvedLoan.status());

        assertEquals(
                new BigDecimal("50000.00"),
                approvedLoan.approvedAmount()
        );

        verify(loanRepository)
                .findByStatus(LoanStatus.APPROVED);
    }
}