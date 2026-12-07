package com.quickcash.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "loans")
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long loanId;

    @Column(nullable = false, unique = true, length = 30)
    private String loanCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "borrower_id", nullable = false)
    private Borrower borrower;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal requestedAmount;

    @Column(precision = 12, scale = 2)
    private BigDecimal approvedAmount;

    @Column(nullable = false, length = 500)
    private String purpose;

    @Column(nullable = false)
    private Integer repaymentMonths;

    @Column(precision = 5, scale = 2)
    private BigDecimal interestRate;

    @Column(precision = 12, scale = 2)
    private BigDecimal outstandingBalance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LoanStatus status = LoanStatus.PENDING;

    @Column(nullable = false, updatable = false)
    private LocalDateTime applicationDate;

    private LocalDateTime reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_collector_id")
    private User assignedCollector;


    @Column(length = 500)
    private String rejectionReason;

    @PrePersist
    public void onCreate() {
        applicationDate = LocalDateTime.now();
    }


    // Identifies the repayment method
    @Column(
            name = "repayment_plan_type",
            nullable = false,
            length = 30
    )
    private String repaymentPlanType =
            "MONTHLY_PRINCIPAL_ONLY";

    // Total amount the borrower must repay
    @Column(
            name = "total_repayment_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal totalRepaymentAmount;

    // Total interest amount
    @Column(
            name = "interest_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal interestAmount;

    // Number of daily installments
    @Column(name = "repayment_days")
    private Integer repaymentDays;


    // Requested preference is independent of the manager's approved repaymentPlanType.
    @Column(name="preferred_repayment_plan_type",length=30)
    private String preferredRepaymentPlanType;
    @Column(name="preferred_repayment_days")
    private Integer preferredRepaymentDays;

    @Column(name="borrower_terms_decision",length=20)
    private String borrowerTermsDecision;
    @Column(name="terms_accepted_hash",length=64)
    private String termsAcceptedHash;
    private LocalDateTime termsAcceptedAt;
    private LocalDateTime termsDeclinedAt;
    @Column(length=500)
    private String termsDeclineReason;
    @Column(length=500)
    private String cancellationReason;
    private LocalDateTime cancelledAt;
    public Loan() {
    }

    public Long getLoanId() {
        return loanId;
    }

    public void setLoanId(Long loanId) {
        this.loanId = loanId;
    }

    public String getLoanCode() {
        return loanCode;
    }

    public void setLoanCode(String loanCode) {
        this.loanCode = loanCode;
    }

    public Borrower getBorrower() {
        return borrower;
    }

    public void setBorrower(Borrower borrower) {
        this.borrower = borrower;
    }

    public BigDecimal getRequestedAmount() {
        return requestedAmount;
    }

    public void setRequestedAmount(BigDecimal requestedAmount) {
        this.requestedAmount = requestedAmount;
    }

    public BigDecimal getApprovedAmount() {
        return approvedAmount;
    }

    public void setApprovedAmount(BigDecimal approvedAmount) {
        this.approvedAmount = approvedAmount;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public Integer getRepaymentMonths() {
        return repaymentMonths;
    }

    public void setRepaymentMonths(Integer repaymentMonths) {
        this.repaymentMonths = repaymentMonths;
    }

    public BigDecimal getInterestRate() {
        return interestRate;
    }

    public void setInterestRate(BigDecimal interestRate) {
        this.interestRate = interestRate;
    }

    public BigDecimal getOutstandingBalance() {
        return outstandingBalance;
    }

    public void setOutstandingBalance(BigDecimal outstandingBalance) {
        this.outstandingBalance = outstandingBalance;
    }

    public LoanStatus getStatus() {
        return status;
    }

    public void setStatus(LoanStatus status) {
        this.status = status;
    }

    public LocalDateTime getApplicationDate() {
        return applicationDate;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(User reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }


    public User getAssignedCollector() {
        return assignedCollector;
    }

    public void setAssignedCollector(User assignedCollector) {
        this.assignedCollector = assignedCollector;
    }


    public String getRepaymentPlanType() {
        return repaymentPlanType;
    }

    public void setRepaymentPlanType(String repaymentPlanType) {
        this.repaymentPlanType = repaymentPlanType;
    }

    public BigDecimal getTotalRepaymentAmount() {
        return totalRepaymentAmount;
    }

    public void setTotalRepaymentAmount(
            BigDecimal totalRepaymentAmount
    ) {
        this.totalRepaymentAmount = totalRepaymentAmount;
    }

    public BigDecimal getInterestAmount() {
        return interestAmount;
    }

    public void setInterestAmount(BigDecimal interestAmount) {
        this.interestAmount = interestAmount;
    }

    public Integer getRepaymentDays() {
        return repaymentDays;
    }

    public void setRepaymentDays(Integer repaymentDays) {
        this.repaymentDays = repaymentDays;
    }



    public String getPreferredRepaymentPlanType(){ return preferredRepaymentPlanType; }
    public void setPreferredRepaymentPlanType(String v){ preferredRepaymentPlanType=v; }
    public Integer getPreferredRepaymentDays(){ return preferredRepaymentDays; }
    public void setPreferredRepaymentDays(Integer v){ preferredRepaymentDays=v; }
    public String getBorrowerTermsDecision(){ return borrowerTermsDecision; }
    public void setBorrowerTermsDecision(String v){ borrowerTermsDecision=v; }
    public String getTermsAcceptedHash(){ return termsAcceptedHash; }
    public void setTermsAcceptedHash(String v){ termsAcceptedHash=v; }
    public LocalDateTime getTermsAcceptedAt(){ return termsAcceptedAt; }
    public void setTermsAcceptedAt(LocalDateTime v){ termsAcceptedAt=v; }
    public LocalDateTime getTermsDeclinedAt(){ return termsDeclinedAt; }
    public void setTermsDeclinedAt(LocalDateTime v){ termsDeclinedAt=v; }
    public String getTermsDeclineReason(){ return termsDeclineReason; }
    public void setTermsDeclineReason(String v){ termsDeclineReason=v; }
    public String getCancellationReason(){ return cancellationReason; }
    public void setCancellationReason(String v){ cancellationReason=v; }
    public LocalDateTime getCancelledAt(){ return cancelledAt; }
    public void setCancelledAt(LocalDateTime v){ cancelledAt=v; }
}