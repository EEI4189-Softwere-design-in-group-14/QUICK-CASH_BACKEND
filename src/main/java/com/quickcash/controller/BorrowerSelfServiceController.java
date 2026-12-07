package com.quickcash.controller;

import com.quickcash.dto.BorrowerSelfServiceDtos;
import com.quickcash.service.BorrowerSelfService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@RequestMapping("/api/borrower")
@PreAuthorize("hasRole('BORROWER')")
public class BorrowerSelfServiceController {
    private final BorrowerSelfService service;
    public BorrowerSelfServiceController(BorrowerSelfService service){this.service=service;}
    @GetMapping("/profile")
    public BorrowerSelfServiceDtos.Profile profile(Principal p){return service.profile(p.getName());}
    @PutMapping("/profile")
    public BorrowerSelfServiceDtos.Profile update(Principal p,@Valid @RequestBody BorrowerSelfServiceDtos.UpdateProfile req){
        return service.updateProfile(p.getName(),req);
    }
    @PostMapping("/profile/change-password")
    public ResponseEntity<Void> change(Principal p,@Valid @RequestBody BorrowerSelfServiceDtos.ChangePassword req){
        service.changePassword(p.getName(),req);return ResponseEntity.noContent().build();
    }
    @GetMapping("/notification-settings")
    public BorrowerSelfServiceDtos.Settings settings(Principal p){return service.getSettings(p.getName());}
    @PutMapping("/notification-settings")
    public BorrowerSelfServiceDtos.Settings setSettings(Principal p,@Valid @RequestBody BorrowerSelfServiceDtos.UpdateSettings req){
        return service.updateSettings(p.getName(),req);
    }
}
