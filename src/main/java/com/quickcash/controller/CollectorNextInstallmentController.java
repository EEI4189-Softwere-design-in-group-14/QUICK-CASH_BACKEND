
package com.quickcash.controller;

import com.quickcash.entity.LoanInstallment;
import com.quickcash.repository.LoanInstallmentRepository;
import com.quickcash.service.CollectorAssignmentService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@PreAuthorize("hasRole('COLLECTOR')")
public class CollectorNextInstallmentController {

    private final CollectorAssignmentService assignmentService;
    private final LoanInstallmentRepository installmentRepository;

    public CollectorNextInstallmentController(
            CollectorAssignmentService assignmentService,
            LoanInstallmentRepository installmentRepository) {

        this.assignmentService = assignmentService;
        this.installmentRepository = installmentRepository;
    }

    public record NextInstallmentResponse(
            Integer installmentNumber,
            LocalDate dueDate,
            BigDecimal remainingAmount,
            String status
    ) {}

    @GetMapping("/api/collector/loans/{loanId}/next-installment")
    @Transactional(readOnly = true)
    public NextInstallmentResponse nextInstallment(
            @PathVariable Long loanId,
            Authentication authentication) {

        // Only the assigned active Collector can view this loan.
        assignmentService.getMyAssignedLoan(
                loanId,
                authentication.getName()
        );

        List<LoanInstallment> installments =
                installmentRepository
                        .findByLoanLoanIdOrderByInstallmentNumberAsc(loanId);

        if (installments.isEmpty()) {
            return new NextInstallmentResponse(
                    null, null, null, "SCHEDULE_NOT_AVAILABLE"
            );
        }

        for (LoanInstallment installment : installments) {

            BigDecimal paid = installment.getPaidAmount() == null
                    ? BigDecimal.ZERO
                    : installment.getPaidAmount();

            BigDecimal remaining = installment.getTotalDue()
                    .subtract(paid)
                    .max(BigDecimal.ZERO);

            if (remaining.signum() > 0) {
                return new NextInstallmentResponse(
                        installment.getInstallmentNumber(),
                        installment.getDueDate(),
                        remaining,
                        "UNPAID"
                );
            }
        }

        return new NextInstallmentResponse(
                null, null, null, "ALL_PAID"
        );
    }
}
