package com.quickcash.service;

import com.quickcash.dto.InstallmentResponse;
import com.quickcash.repository.LoanInstallmentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class CollectorInstallmentService {

    private final CollectorAssignmentService assignmentService;
    private final LoanInstallmentRepository installmentRepository;

    public CollectorInstallmentService(
            CollectorAssignmentService assignmentService,
            LoanInstallmentRepository installmentRepository
    ) {
        this.assignmentService = assignmentService;
        this.installmentRepository = installmentRepository;
    }

    @Transactional(readOnly = true)
    public List<InstallmentResponse> getInstallments(
            Long loanId,
            String collectorEmail
    ) {

        // Verify active collector and loan assignment.
        assignmentService.getMyAssignedLoan(
                loanId,
                collectorEmail
        );

        LocalDate today = LocalDate.now(
                ZoneId.of("Asia/Colombo")
        );

        return installmentRepository
                .findByLoanLoanIdOrderByInstallmentNumberAsc(loanId)
                .stream()
                .map(installment ->
                        new InstallmentResponse(installment, today)
                )
                .toList();
    }
}