package com.quickcash.service;

import com.quickcash.entity.Loan;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Immutable snapshot fingerprint; never trust terms or amounts from a client. */
public final class BorrowerTermsGuard {
    private BorrowerTermsGuard() {}

    public static BigDecimal total(Loan loan) {
        if ("DAILY_FIXED_TOTAL".equals(loan.getRepaymentPlanType())) {
            return loan.getTotalRepaymentAmount();
        }
        // Existing monthly schedule creates principal-only installments.
        return loan.getApprovedAmount();
    }

    public static boolean complete(Loan loan) {
        if (loan.getApprovedAmount() == null || loan.getApprovedAmount().signum() <= 0
                || loan.getInterestRate() == null || loan.getRepaymentPlanType() == null) return false;
        if ("MONTHLY_PRINCIPAL_ONLY".equals(loan.getRepaymentPlanType()))
            return loan.getRepaymentMonths() != null && loan.getRepaymentMonths() > 0;
        if ("DAILY_FIXED_TOTAL".equals(loan.getRepaymentPlanType()))
            return loan.getRepaymentDays() != null && loan.getRepaymentDays() > 0
                    && loan.getTotalRepaymentAmount() != null
                    && loan.getTotalRepaymentAmount().compareTo(loan.getApprovedAmount()) >= 0;
        return false;
    }

    private static String number(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    public static String fingerprint(Loan loan) {
        if (!complete(loan)) throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Manager-approved repayment terms are incomplete");
        String data = "QuickCashTermsV1|" + loan.getLoanId() + "|" + loan.getLoanCode()
                + "|" + number(loan.getApprovedAmount()) + "|" + number(loan.getInterestRate())
                + "|" + loan.getRepaymentPlanType() + "|" + loan.getRepaymentMonths()
                + "|" + loan.getRepaymentDays() + "|" + number(total(loan));
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    /** Legacy approved records have NULL decision; new applications are explicitly PENDING. */
    public static void requireAcceptedForDisbursement(Loan loan) {
        // Newly submitted loans always contain a stored preference; older records
        // with a NULL preference predate the consent workflow and are left on
        // existing legacy behavior. Migrate them separately before production.
        if (loan.getPreferredRepaymentPlanType() == null) return;
        if (!"ACCEPTED".equals(loan.getBorrowerTermsDecision())
                || loan.getTermsAcceptedAt() == null
                || !fingerprint(loan).equals(loan.getTermsAcceptedHash())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Borrower must accept the exact final loan terms before disbursement");
        }
    }
}
