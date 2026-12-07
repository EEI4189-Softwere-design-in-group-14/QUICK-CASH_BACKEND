package com.quickcash.service;

import com.quickcash.dto.BorrowerLoanExtrasDtos;
import com.quickcash.entity.*;
import com.quickcash.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BorrowerLoanExtrasServiceTest {
    private final LoanRepository loans = mock(LoanRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final BorrowerLoanExtrasService service = new BorrowerLoanExtrasService(loans,users,audit);
    private Loan loan;
    private User borrowerUser;
    @BeforeEach void setup(){
        borrowerUser=new User();borrowerUser.setUserId(7L);borrowerUser.setEmail("borrower@example.test");
        borrowerUser.setRole(Role.BORROWER);borrowerUser.setStatus(UserStatus.ACTIVE);
        Borrower borrower=new Borrower();borrower.setBorrowerId(12L);borrower.setUser(borrowerUser);
        loan=new Loan();loan.setLoanId(22L);loan.setLoanCode("LN-2026-TEST");loan.setBorrower(borrower);
        loan.setStatus(LoanStatus.APPROVED);loan.setApprovedAmount(new BigDecimal("1000.00"));
        loan.setRepaymentPlanType("MONTHLY_PRINCIPAL_ONLY");loan.setRepaymentMonths(2);
        loan.setInterestRate(new BigDecimal("0.00"));loan.setPreferredRepaymentPlanType("MONTHLY_PRINCIPAL_ONLY");
        loan.setBorrowerTermsDecision("PENDING");
        when(users.findByEmail("borrower@example.test")).thenReturn(Optional.of(borrowerUser));
    }
    @Test void ownershipIsRequired(){
        User other=new User();other.setUserId(8L);
        Borrower otherBorrower=new Borrower();otherBorrower.setUser(other);loan.setBorrower(otherBorrower);
        when(loans.findById(22L)).thenReturn(Optional.of(loan));
        var e=assertThrows(ResponseStatusException.class,()->service.terms("borrower@example.test",22L));
        assertEquals(404,e.getStatusCode().value());
    }
    @Test void acceptRequiresExactHash(){
        when(loans.findByIdForUpdate(22L)).thenReturn(Optional.of(loan));
        var e=assertThrows(ResponseStatusException.class,()->service.decide("borrower@example.test",22L,
                new BorrowerLoanExtrasDtos.Decision("ACCEPTED","0".repeat(64),null)));
        assertEquals(409,e.getStatusCode().value());
        verify(loans,never()).save(any());
    }
    @Test void validAcceptanceIsRecorded(){
        when(loans.findByIdForUpdate(22L)).thenReturn(Optional.of(loan));
        var t=service.decide("borrower@example.test",22L,
            new BorrowerLoanExtrasDtos.Decision("ACCEPTED",BorrowerTermsGuard.fingerprint(loan),null));
        assertEquals("ACCEPTED",t.decision());
        assertNotNull(loan.getTermsAcceptedAt());
        verify(loans).save(loan);
        verify(audit).record(eq(borrowerUser),eq(AuditAction.BORROWER_TERMS_ACCEPTED),eq("LOAN"),eq(22L),anyString(),anyString());
    }
    @Test void pendingLoanCanBeCancelled(){
        loan.setStatus(LoanStatus.PENDING);
        when(loans.findByIdForUpdate(22L)).thenReturn(Optional.of(loan));
        service.cancel("borrower@example.test",22L,new BorrowerLoanExtrasDtos.Cancel("No longer required"));
        assertEquals(LoanStatus.CANCELLED,loan.getStatus());
        verify(loans).save(loan);
    }
    @Test void approvedLoanCannotBeCancelled(){
        when(loans.findByIdForUpdate(22L)).thenReturn(Optional.of(loan));
        var e=assertThrows(ResponseStatusException.class,()->service.cancel("borrower@example.test",22L,
                new BorrowerLoanExtrasDtos.Cancel("Change of mind")));
        assertEquals(409,e.getStatusCode().value());
    }
}
