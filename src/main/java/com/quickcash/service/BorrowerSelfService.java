package com.quickcash.service;

import com.quickcash.dto.BorrowerSelfServiceDtos;
import com.quickcash.entity.*;
import com.quickcash.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;

@Service
public class BorrowerSelfService {
    private final UserRepository users;
    private final BorrowerRepository borrowers;
    private final BorrowerNotificationPreferencesRepository preferences;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    public BorrowerSelfService(UserRepository users,BorrowerRepository borrowers,
          BorrowerNotificationPreferencesRepository preferences,
          PasswordEncoder passwords,AuditService audit){
        this.users=users;this.borrowers=borrowers;this.preferences=preferences;
        this.passwords=passwords;this.audit=audit;
    }
    private User currentUser(String email){
        User user=users.findByEmail(email).orElseThrow(()->new ResponseStatusException(HttpStatus.FORBIDDEN,"Borrower account required"));
        if(user.getRole()!=Role.BORROWER||user.getStatus()!=UserStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Active borrower account required");
        return user;
    }
    private Borrower currentBorrower(User u) {
        return borrowers.findByUserUserId(u.getUserId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Borrower profile missing"));
    }
    @Transactional(readOnly=true)
    public BorrowerSelfServiceDtos.Profile profile(String email){
        return BorrowerSelfServiceDtos.Profile.from(currentBorrower(currentUser(email)));
    }
    @Transactional
    public BorrowerSelfServiceDtos.Profile updateProfile(String email,BorrowerSelfServiceDtos.UpdateProfile req){
        User u=currentUser(email);
        Borrower b=currentBorrower(u);
        if(!passwords.matches(req.currentPassword(),u.getPassword()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Current password is incorrect");
        String phone=req.phone().trim();
        users.findByPhone(phone).ifPresent(other->{
            if(!other.getUserId().equals(u.getUserId()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Phone number belongs to another account");
        });
        u.setPhone(phone);
        b.setAddress(req.address().trim());
        b.setOccupation(req.occupation()==null?null:req.occupation().trim());
        users.save(u);borrowers.save(b);
        audit.record(u,AuditAction.BORROWER_PROFILE_UPDATED,"USER",u.getUserId(),u.getEmail(),"Borrower updated contact details");
        return BorrowerSelfServiceDtos.Profile.from(b);
    }
    @Transactional
    public void changePassword(String email,BorrowerSelfServiceDtos.ChangePassword req){
        User u=currentUser(email);
        if(req.newPassword().getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password must be <=72 UTF-8 bytes");
        if(!passwords.matches(req.currentPassword(),u.getPassword()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Current password is incorrect");
        if(passwords.matches(req.newPassword(),u.getPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a different password");
        u.setPassword(passwords.encode(req.newPassword()));
        // Auth version is included in borrower JWTs. Increment to revoke existing sessions.
        u.setAuthVersion(u.getAuthVersion() + 1);
        users.save(u);
        audit.record(u,AuditAction.BORROWER_PASSWORD_CHANGED,"USER",u.getUserId(),u.getEmail(),"Borrower changed password");
        // JwtService rejects bearer tokens issued with the previous auth version.
    }
    @Transactional(readOnly=true)
    public BorrowerSelfServiceDtos.Settings getSettings(String email){
        User u=currentUser(email);
        return preferences.findByUser_UserId(u.getUserId())
                .map(BorrowerSelfServiceDtos.Settings::from)
                .orElse(new BorrowerSelfServiceDtos.Settings(true,true,true,false));
    }
    @Transactional
    public BorrowerSelfServiceDtos.Settings updateSettings(String email,BorrowerSelfServiceDtos.UpdateSettings req){
        User u=currentUser(email);
        BorrowerNotificationPreferences p=preferences.findByUser_UserId(u.getUserId()).orElseGet(()->{
            BorrowerNotificationPreferences value=new BorrowerNotificationPreferences();value.setUser(u);return value;
        });
        p.setLoanUpdates(req.loanUpdates());p.setPaymentReminders(req.paymentReminders());
        p.setPaymentNotifications(req.paymentNotifications());p.setSmsAlerts(req.smsAlerts());
        preferences.save(p);
        audit.record(u,AuditAction.BORROWER_NOTIFICATION_PREFERENCES_UPDATED,"USER",u.getUserId(),u.getEmail(),"Borrower updated notification preferences");
        return BorrowerSelfServiceDtos.Settings.from(p);
    }
}
