package com.quickcash.service;

import com.quickcash.dto.BorrowerSelfServiceDtos;
import com.quickcash.entity.*;
import com.quickcash.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BorrowerSelfServiceTest {
    private final UserRepository users=mock(UserRepository.class);
    private final BorrowerRepository borrowers=mock(BorrowerRepository.class);
    private final BorrowerNotificationPreferencesRepository preferences=mock(BorrowerNotificationPreferencesRepository.class);
    private final PasswordEncoder passwords=mock(PasswordEncoder.class);
    private final AuditService audit=mock(AuditService.class);
    private final BorrowerSelfService service=new BorrowerSelfService(users,borrowers,preferences,passwords,audit);
    private User user;
    private Borrower borrower;
    @BeforeEach void setup(){
        user=new User();user.setUserId(5L);user.setEmail("borrower@example.test");user.setRole(Role.BORROWER);
        user.setStatus(UserStatus.ACTIVE);user.setPassword("bcrypt");user.setPhone("0771234567");
        borrower=new Borrower();borrower.setBorrowerId(14L);borrower.setUser(user);borrower.setAddress("Test Address");
        when(users.findByEmail("borrower@example.test")).thenReturn(Optional.of(user));
        when(borrowers.findByUserUserId(5L)).thenReturn(Optional.of(borrower));
    }
    @Test void rejectsWrongCurrentPassword(){
        when(passwords.matches("incorrect","bcrypt")).thenReturn(false);
        var ex=assertThrows(ResponseStatusException.class,()->service.changePassword("borrower@example.test",
            new BorrowerSelfServiceDtos.ChangePassword("incorrect","NewPassword1234!")));
        assertEquals(403,ex.getStatusCode().value());
        verify(users,never()).save(any());
    }
    @Test void changingPasswordRevokesPreviousBorrowerTokens(){
        when(passwords.matches("current","bcrypt")).thenReturn(true);
        when(passwords.matches("VerySecureNewPassword1234!","bcrypt")).thenReturn(false);
        when(passwords.encode("VerySecureNewPassword1234!")).thenReturn("new-bcrypt-hash");
        service.changePassword("borrower@example.test",
            new BorrowerSelfServiceDtos.ChangePassword("current","VerySecureNewPassword1234!"));
        assertEquals(1, user.getAuthVersion());
        verify(users).save(user);
    }
    @Test void otherUserPhoneIsRejected(){
        when(passwords.matches("current","bcrypt")).thenReturn(true);
        User other=new User();other.setUserId(99L);
        when(users.findByPhone("0777777777")).thenReturn(Optional.of(other));
        var ex=assertThrows(ResponseStatusException.class,()->service.updateProfile("borrower@example.test",
            new BorrowerSelfServiceDtos.UpdateProfile("0777777777","New Test Address","Teacher","current")));
        assertEquals(409,ex.getStatusCode().value());
    }
    @Test void savedPreferencesAreIsolatedToCurrentAccount(){
        BorrowerNotificationPreferences p=new BorrowerNotificationPreferences();p.setUser(user);
        when(preferences.findByUser_UserId(5L)).thenReturn(Optional.of(p));
        var result=service.updateSettings("borrower@example.test",new BorrowerSelfServiceDtos.UpdateSettings(false,true,false,false));
        assertFalse(result.loanUpdates());assertFalse(result.paymentNotifications());
        verify(preferences).save(p);
        verify(audit).record(eq(user),eq(AuditAction.BORROWER_NOTIFICATION_PREFERENCES_UPDATED),eq("USER"),eq(5L),anyString(),anyString());
    }
}
