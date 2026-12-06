package com.quickcash.controller;

import com.quickcash.dto.CreateManagerRequest;
import com.quickcash.dto.ManagerResponse;
import com.quickcash.dto.UpdateManagerStatusRequest;
import com.quickcash.service.OwnerCollectorService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/owner/collectors")
@PreAuthorize("hasRole('OWNER')")
public class OwnerCollectorController {

    private final OwnerCollectorService ownerCollectorService;

    public OwnerCollectorController(
            OwnerCollectorService ownerCollectorService
    ) {
        this.ownerCollectorService = ownerCollectorService;
    }

    // Create collector

    @PostMapping
    public ResponseEntity<ManagerResponse> createCollector(
            @Valid @RequestBody CreateManagerRequest request,
            Principal principal
    ) {

        ManagerResponse response =
                ownerCollectorService.createCollector(
                        request,
                        principal.getName()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Get all collectors

    @GetMapping
    public List<ManagerResponse> getAllCollectors(
            Principal principal
    ) {

        return ownerCollectorService.getAllCollectors(
                principal.getName()
        );
    }

    // Update collector status

    @PatchMapping("/{collectorId}/status")
    public ManagerResponse updateCollectorStatus(
            @PathVariable Long collectorId,
            @Valid @RequestBody UpdateManagerStatusRequest request,
            Principal principal
    ) {

        return ownerCollectorService.updateCollectorStatus(
                collectorId,
                request,
                principal.getName()
        );
    }
}