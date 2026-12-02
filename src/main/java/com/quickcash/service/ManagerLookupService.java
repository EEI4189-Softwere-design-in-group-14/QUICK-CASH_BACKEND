package com.quickcash.service;

import com.quickcash.entity.LoanStatus;
import com.quickcash.entity.Role;
import com.quickcash.entity.UserStatus;

import com.quickcash.repository.LoanRepository;
import com.quickcash.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ManagerLookupService {

    private final LoanRepository loanRepository;
    private final UserRepository userRepository;

    public ManagerLookupService(
            LoanRepository loanRepository,
            UserRepository userRepository
    ) {
        this.loanRepository = loanRepository;
        this.userRepository = userRepository;
    }

    // Approved loans available for OTP disbursement.
    @Transactional(readOnly = true)
    public List<ApprovedLoanResponse> getApprovedLoans() {

        return loanRepository
                .findByStatus(LoanStatus.APPROVED)
                .stream()
                .filter(loan ->
                        loan.getApprovedAmount() != null
                                && loan.getApprovedAmount().signum() > 0
                )
                .map(loan -> new ApprovedLoanResponse(
                        loan.getLoanId(),
                        loan.getLoanCode(),
                        loan.getBorrower().getBorrowerCode(),
                        loan.getApprovedAmount(),
                        loan.getStatus().name()
                ))
                .toList();
    }

    // Active collectors eligible for loan assignments.
    @Transactional(readOnly = true)
    public List<AvailableCollectorResponse>
    getAvailableCollectors() {

        return userRepository
                .findByRoleOrderByUserIdAsc(Role.COLLECTOR)
                .stream()
                .filter(user ->
                        user.getStatus() == UserStatus.ACTIVE
                )
                .map(user -> new AvailableCollectorResponse(
                        user.getUserId(),
                        user.getFullName(),
                        user.getStatus().name()
                ))
                .toList();
    }

    public record ApprovedLoanResponse(
            Long loanId,
            String loanCode,
            String borrowerCode,
            BigDecimal approvedAmount,
            String status
    ) {
    }

    public record AvailableCollectorResponse(
            Long userId,
            String fullName,
            String status
    ) {
    }
}