package com.quickcash.controller;

import com.quickcash.service.ManagerLookupService;
import com.quickcash.service.ManagerLookupService.ApprovedLoanResponse;
import com.quickcash.service.ManagerLookupService.AvailableCollectorResponse;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/manager")
@PreAuthorize("hasAnyRole('MANAGER', 'OWNER')")
public class ManagerLookupController {

    private final ManagerLookupService lookupService;

    public ManagerLookupController(
            ManagerLookupService lookupService
    ) {
        this.lookupService = lookupService;
    }

    @GetMapping("/loans/approved")
    public List<ApprovedLoanResponse> getApprovedLoans() {

        return lookupService.getApprovedLoans();
    }

    @GetMapping("/collectors/available")
    public List<AvailableCollectorResponse>
    getAvailableCollectors() {

        return lookupService.getAvailableCollectors();
    }
}