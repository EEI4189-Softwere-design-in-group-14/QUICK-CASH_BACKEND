package com.quickcash.service;

import com.quickcash.dto.InstallmentResponse;
import com.quickcash.repository.LoanInstallmentRepository;
import com.quickcash.repository.LoanRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class ManagerInstallmentService {

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;

    public ManagerInstallmentService(
            LoanRepository loanRepository,
            LoanInstallmentRepository installmentRepository
    ) {
        this.loanRepository = loanRepository;
        this.installmentRepository = installmentRepository;
    }

    @Transactional(readOnly = true)
    public List<InstallmentResponse> getInstallments(
            Long loanId
    ) {

        if (!loanRepository.existsById(loanId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Loan not found"
            );
        }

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