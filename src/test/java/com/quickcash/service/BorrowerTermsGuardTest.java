package com.quickcash.service;

import com.quickcash.entity.Loan;
import com.quickcash.entity.LoanStatus;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class BorrowerTermsGuardTest {
    private Loan loan() {
        Loan l=new Loan();
        l.setLoanId(42L);l.setLoanCode("LN-TEST-001");
        l.setStatus(LoanStatus.APPROVED);
        l.setApprovedAmount(new BigDecimal("10000.00"));
        l.setInterestRate(new BigDecimal("12.00"));
        l.setRepaymentMonths(6);
        l.setRepaymentPlanType("MONTHLY_PRINCIPAL_ONLY");
        return l;
    }
    @Test void pendingConsentPreventsDisbursement(){
        Loan l=loan();l.setPreferredRepaymentPlanType("MONTHLY_PRINCIPAL_ONLY");l.setBorrowerTermsDecision("PENDING");
        assertThrows(ResponseStatusException.class,()->BorrowerTermsGuard.requireAcceptedForDisbursement(l));
    }
    @Test void matchingAcceptancePermitsDisbursement(){
        Loan l=loan();l.setPreferredRepaymentPlanType("MONTHLY_PRINCIPAL_ONLY");l.setBorrowerTermsDecision("ACCEPTED");
        l.setTermsAcceptedHash(BorrowerTermsGuard.fingerprint(l));
        l.setTermsAcceptedAt(LocalDateTime.now());
        assertDoesNotThrow(()->BorrowerTermsGuard.requireAcceptedForDisbursement(l));
    }
    @Test void changedAmountsInvalidateAcceptedTerms(){
        Loan l=loan();l.setPreferredRepaymentPlanType("MONTHLY_PRINCIPAL_ONLY");l.setBorrowerTermsDecision("ACCEPTED");
        l.setTermsAcceptedHash(BorrowerTermsGuard.fingerprint(l));
        l.setTermsAcceptedAt(LocalDateTime.now());
        l.setApprovedAmount(new BigDecimal("9000.00"));
        assertThrows(ResponseStatusException.class,()->BorrowerTermsGuard.requireAcceptedForDisbursement(l));
    }
    @Test void newLoanWithNullDecisionIsBlocked(){
        Loan l=loan();l.setPreferredRepaymentPlanType("DAILY_FIXED_TOTAL");
        assertThrows(ResponseStatusException.class,()->BorrowerTermsGuard.requireAcceptedForDisbursement(l));
    }
    @Test void legacyUnenrolledLoanIsNotBlocked(){
        assertDoesNotThrow(()->BorrowerTermsGuard.requireAcceptedForDisbursement(loan()));
    }
    @Test void dailyAndMonthlyTotalsMatchExistingScheduleRules(){
        Loan l=loan();assertEquals(0,new BigDecimal("10000").compareTo(BorrowerTermsGuard.total(l)));
        l.setRepaymentPlanType("DAILY_FIXED_TOTAL");l.setRepaymentDays(100);
        l.setTotalRepaymentAmount(new BigDecimal("11000.00"));
        assertEquals(0,new BigDecimal("11000").compareTo(BorrowerTermsGuard.total(l)));
    }
}
