package com.quickcash.controller;

import com.quickcash.dto.StaffPasswordResetRequest;
import com.quickcash.service.StaffPasswordResetService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class StaffPasswordResetController {

    private final StaffPasswordResetService service;

    public StaffPasswordResetController(
            StaffPasswordResetService service
    ) {
        this.service = service;
    }

    @PostMapping("/owner/staff/{id}/password-reset")
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void invite(
            @PathVariable Long id,
            Authentication authentication
    ) {

        service.invite(
                id,
                authentication.getName()
        );
    }

    @PostMapping("/auth/staff-password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(
            @Valid @RequestBody StaffPasswordResetRequest request
    ) {

        service.complete(
                request.token(),
                request.password()
        );
    }
}