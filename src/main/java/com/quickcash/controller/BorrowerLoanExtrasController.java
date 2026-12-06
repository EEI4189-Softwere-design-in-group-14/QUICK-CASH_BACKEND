package com.quickcash.controller;

import com.quickcash.dto.BorrowerLoanExtrasDtos;
import com.quickcash.service.BorrowerLoanExtrasService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@RequestMapping("/api/borrower/loans")
@PreAuthorize("hasRole('BORROWER')")
public class BorrowerLoanExtrasController {
    private final BorrowerLoanExtrasService service;
    public BorrowerLoanExtrasController(BorrowerLoanExtrasService service){this.service=service;}

    @GetMapping("/{loanId}/terms")
    public BorrowerLoanExtrasDtos.Terms terms(Principal p,@PathVariable Long loanId){return service.terms(p.getName(),loanId);}

    @PostMapping("/{loanId}/terms/decision")
    public BorrowerLoanExtrasDtos.Terms decide(Principal p,@PathVariable Long loanId,
             @Valid @RequestBody BorrowerLoanExtrasDtos.Decision req){return service.decide(p.getName(),loanId,req);}

    @PostMapping("/{loanId}/cancel")
    public ResponseEntity<Void> cancel(Principal p,@PathVariable Long loanId,
             @Valid @RequestBody BorrowerLoanExtrasDtos.Cancel req){service.cancel(p.getName(),loanId,req);return ResponseEntity.noContent().build();}
}
