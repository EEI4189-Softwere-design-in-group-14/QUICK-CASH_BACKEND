package com.quickcash.service;

import com.quickcash.dto.BorrowerLoanExtrasDtos;
import com.quickcash.entity.*;
import com.quickcash.repository.LoanRepository;
import com.quickcash.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;

@Service
public class BorrowerLoanExtrasService {
    private final LoanRepository loans;
    private final UserRepository users;
    private final AuditService audit;
    public BorrowerLoanExtrasService(LoanRepository loans, UserRepository users, AuditService audit) {
        this.loans=loans;this.users=users;this.audit=audit;
    }
    private User activeBorrower(String email) {
        User u = users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,"Borrower account required"));
        if (u.getRole()!=Role.BORROWER || u.getStatus()!=UserStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Active borrower account required");
        return u;
    }
    private void own(User u, Loan l) {
        if (!l.getBorrower().getUser().getUserId().equals(u.getUserId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Loan not found");
    }
    @Transactional(readOnly=true)
    public BorrowerLoanExtrasDtos.Terms terms(String email,Long loanId) {
        User u=activeBorrower(email);
        Loan l=loans.findById(loanId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Loan not found"));
        own(u,l);
        if (l.getStatus()!=LoanStatus.APPROVED && l.getStatus()!=LoanStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Loan is not approved");
        return BorrowerLoanExtrasDtos.Terms.from(l);
    }
    @Transactional
    public BorrowerLoanExtrasDtos.Terms decide(String email,Long loanId,BorrowerLoanExtrasDtos.Decision req) {
        User u=activeBorrower(email);
        Loan l=loans.findByIdForUpdate(loanId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Loan not found"));
        own(u,l);
        if (l.getStatus()!=LoanStatus.APPROVED)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Only approved, not-yet-disbursed loans may be reviewed");
        String expected=BorrowerTermsGuard.fingerprint(l);
        if (!expected.equals(req.termsHash()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Loan terms changed; refresh and review again");
        String current=l.getBorrowerTermsDecision();
        if ("ACCEPTED".equals(current)) {
            if ("ACCEPTED".equals(req.decision()) && expected.equals(l.getTermsAcceptedHash())) return BorrowerLoanExtrasDtos.Terms.from(l);
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Final terms already accepted");
        }
        if ("DECLINED".equals(current))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Terms already declined; contact Manager for review");
        if ("DECLINED".equals(req.decision())) {
            if (req.reason()==null || req.reason().trim().length()<5)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Provide a decline reason (at least 5 characters)");
            l.setBorrowerTermsDecision("DECLINED");
            l.setTermsDeclinedAt(LocalDateTime.now());
            l.setTermsDeclineReason(req.reason().trim());
            audit.record(u,AuditAction.BORROWER_TERMS_DECLINED,"LOAN",l.getLoanId(),l.getLoanCode(),"Borrower declined approved terms");
        } else {
            l.setBorrowerTermsDecision("ACCEPTED");
            l.setTermsAcceptedHash(expected);
            l.setTermsAcceptedAt(LocalDateTime.now());
            l.setTermsDeclinedAt(null);
            l.setTermsDeclineReason(null);
            audit.record(u,AuditAction.BORROWER_TERMS_ACCEPTED,"LOAN",l.getLoanId(),l.getLoanCode(),"Borrower accepted exact approved terms");
        }
        loans.save(l);
        return BorrowerLoanExtrasDtos.Terms.from(l);
    }
    @Transactional
    public void cancel(String email,Long loanId,BorrowerLoanExtrasDtos.Cancel req) {
        User u=activeBorrower(email);
        Loan l=loans.findByIdForUpdate(loanId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Loan not found"));
        own(u,l);
        if (l.getStatus()!=LoanStatus.PENDING)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Only PENDING applications can be cancelled");
        l.setStatus(LoanStatus.CANCELLED);
        l.setCancellationReason(req.reason().trim());
        l.setCancelledAt(LocalDateTime.now());
        loans.save(l);
        audit.record(u,AuditAction.BORROWER_LOAN_CANCELLED,"LOAN",l.getLoanId(),l.getLoanCode(),"Borrower cancelled pending application");
    }
}
