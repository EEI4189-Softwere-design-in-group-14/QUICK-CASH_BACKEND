package com.quickcash.controller;

import com.quickcash.dto.InstallmentResponse;
import com.quickcash.service.CollectorInstallmentService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/collector/loans")
@PreAuthorize("hasRole('COLLECTOR')")
public class CollectorInstallmentController {

    private final CollectorInstallmentService installmentService;

    public CollectorInstallmentController(
            CollectorInstallmentService installmentService
    ) {
        this.installmentService = installmentService;
    }

    @GetMapping("/{loanId}/installments")
    public List<InstallmentResponse> getInstallments(
            @PathVariable Long loanId,
            Authentication authentication
    ) {
        return installmentService.getInstallments(
                loanId,
                authentication.getName()
        );
    }
}