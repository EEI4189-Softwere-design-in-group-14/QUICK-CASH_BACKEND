package com.quickcash.controller;

import com.quickcash.dto.InstallmentResponse;
import com.quickcash.service.ManagerInstallmentService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/manager/loans")
@PreAuthorize("hasRole('MANAGER')")
public class ManagerInstallmentController {

    private final ManagerInstallmentService installmentService;

    public ManagerInstallmentController(
            ManagerInstallmentService installmentService
    ) {
        this.installmentService = installmentService;
    }

    @GetMapping("/{loanId}/installments")
    public List<InstallmentResponse> getInstallments(
            @PathVariable Long loanId
    ) {
        return installmentService.getInstallments(loanId);
    }
}