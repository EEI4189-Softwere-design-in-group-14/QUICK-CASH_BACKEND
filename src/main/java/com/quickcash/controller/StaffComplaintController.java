package com.quickcash.controller;

import com.quickcash.dto.StaffComplaintRequests;
import com.quickcash.dto.StaffComplaintResponse;
import com.quickcash.entity.StaffComplaint;
import com.quickcash.service.StaffComplaintService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/owner/complaints")
@PreAuthorize("hasRole('OWNER')")
public class StaffComplaintController {

    private final StaffComplaintService service;

    public StaffComplaintController(
            StaffComplaintService service
    ) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffComplaintResponse create(
            @Valid @RequestBody StaffComplaintRequests.Create request,
            Authentication authentication
    ) {

        return service.create(
                request,
                authentication.getName()
        );
    }

    @GetMapping
    public List<StaffComplaintResponse> getComplaints(
            @RequestParam(required = false)
            StaffComplaint.Status status,
            Authentication authentication
    ) {

        return service.getComplaints(
                authentication.getName(),
                status
        );
    }

    @PatchMapping("/{id}/status")
    public StaffComplaintResponse review(
            @PathVariable Long id,
            @Valid @RequestBody StaffComplaintRequests.Review request,
            Authentication authentication
    ) {

        return service.review(
                id,
                request,
                authentication.getName()
        );
    }
}