package com.quickcash.controller;

import com.quickcash.dto.StaffApplicationRequests;
import com.quickcash.dto.StaffApplicationResponse;
import com.quickcash.entity.StaffApplication;
import com.quickcash.service.StaffApplicationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class StaffApplicationController {

    private final StaffApplicationService service;

    public StaffApplicationController(
            StaffApplicationService service
    ) {
        this.service = service;
    }

    public record ApplicationReceipt(
            Long id,
            String status
    ) {
    }

    @PostMapping("/auth/staff-applications")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationReceipt submit(
            @Valid @RequestBody StaffApplicationRequests.Apply request
    ) {

        StaffApplicationResponse response =
                service.submit(request);

        return new ApplicationReceipt(
                response.id(),
                response.status().name()
        );
    }

    @GetMapping("/owner/staff-applications")
    @PreAuthorize("hasRole('OWNER')")
    public List<StaffApplicationResponse> getApplications(
            @RequestParam(required = false)
            StaffApplication.Status status,
            Authentication authentication
    ) {

        return service.getApplications(
                authentication.getName(),
                status
        );
    }

    @PatchMapping("/owner/staff-applications/{id}/decision")
    @PreAuthorize("hasRole('OWNER')")
    public StaffApplicationResponse decide(
            @PathVariable Long id,
            @Valid @RequestBody StaffApplicationRequests.Decision request,
            Authentication authentication
    ) {

        return service.decide(
                id,
                request,
                authentication.getName()
        );
    }
}