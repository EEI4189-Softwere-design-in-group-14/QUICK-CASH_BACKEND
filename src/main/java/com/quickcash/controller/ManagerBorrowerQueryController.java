package com.quickcash.controller;

import com.quickcash.dto.PaymentResponse;

import com.quickcash.service.ManagerBorrowerQueryService;
import com.quickcash.service.ManagerBorrowerQueryService.BorrowerSummary;
import com.quickcash.service.ManagerBorrowerQueryService.LoanSummary;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/manager/borrowers")
@PreAuthorize("hasAnyRole('MANAGER', 'OWNER')")
public class ManagerBorrowerQueryController {

    private final ManagerBorrowerQueryService service;

    public ManagerBorrowerQueryController(
            ManagerBorrowerQueryService service
    ) {
        this.service = service;
    }

    // GET all borrowers, search and filter

    @GetMapping
    public List<BorrowerSummary> getBorrowers(

            @RequestParam(required = false)
            String query,

            @RequestParam(
                    defaultValue = "ALL"
            )
            String status
    ) {

        return service.getBorrowers(query, status);
    }

    // GET selected borrower profile

    @GetMapping("/{borrowerId}")
    public BorrowerSummary getBorrower(
            @PathVariable Long borrowerId
    ) {

        return service.getBorrower(borrowerId);
    }

    // GET selected borrower's loans

    @GetMapping("/{borrowerId}/loans")
    public List<LoanSummary> getBorrowerLoans(
            @PathVariable Long borrowerId
    ) {

        return service.getBorrowerLoans(borrowerId);
    }

    // GET selected borrower's payment history

    @GetMapping("/{borrowerId}/payments")
    public List<PaymentResponse> getBorrowerPayments(
            @PathVariable Long borrowerId
    ) {

        return service.getBorrowerPayments(borrowerId);
    }
}