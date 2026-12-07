package com.quickcash.dto;

import com.quickcash.entity.Loan;
import com.quickcash.service.BorrowerTermsGuard;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class BorrowerLoanExtrasDtos {
    private BorrowerLoanExtrasDtos() {}

    public record Cancel(@NotBlank @Size(min=5,max=500) String reason) {}

    public record Decision(
            @NotBlank @Pattern(regexp="ACCEPTED|DECLINED") String decision,
            @NotBlank @Pattern(regexp="[0-9a-f]{64}") String termsHash,
            @Size(max=500) String reason) {}

    public record Terms(
            Long loanId, String loanCode, String loanStatus,
            String preferredRepaymentPlanType, Integer preferredRepaymentDays,
            String repaymentPlanType, BigDecimal requestedAmount,
            BigDecimal approvedAmount, BigDecimal interestRate,
            Integer repaymentMonths, Integer repaymentDays,
            BigDecimal interestAmount, BigDecimal totalRepaymentAmount,
            String scheduleDisclosure, String termsHash,
            String decision, LocalDateTime acceptedAt,
            String declineReason) {
        public static Terms from(Loan loan) {
            boolean daily = "DAILY_FIXED_TOTAL".equals(loan.getRepaymentPlanType());
            return new Terms(loan.getLoanId(),loan.getLoanCode(),loan.getStatus().name(),
                    loan.getPreferredRepaymentPlanType(),loan.getPreferredRepaymentDays(),
                    loan.getRepaymentPlanType(),loan.getRequestedAmount(),
                    loan.getApprovedAmount(),loan.getInterestRate(),
                    loan.getRepaymentMonths(),loan.getRepaymentDays(),loan.getInterestAmount(),
                    BorrowerTermsGuard.total(loan),
                    daily ? "Daily fixed total, schedule starts after disbursement"
                          : "Monthly principal-only installments; current schedule excludes interest charges",
                    BorrowerTermsGuard.fingerprint(loan),
                    loan.getBorrowerTermsDecision() == null ? "LEGACY_NOT_RECORDED" : loan.getBorrowerTermsDecision(),
                    loan.getTermsAcceptedAt(),loan.getTermsDeclineReason());
        }
    }
}
