package com.quickcash.service;

import com.quickcash.entity.*;
import com.quickcash.repository.StaffPasswordResetRepository;
import com.quickcash.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffPasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StaffPasswordResetRepository resetRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SmsGateway smsGateway;

    @Mock
    private AuditService auditService;

    private StaffPasswordResetService service;

    @BeforeEach
    void setUp() {

        service = new StaffPasswordResetService(
                userRepository,
                resetRepository,
                passwordEncoder,
                smsGateway,
                auditService,
                "notify",
                true
        );
    }

    private User user(Long id, Role role) {

        User user = new User();

        user.setUserId(id);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setPhone("0771234567");

        return user;
    }

    private User mockOwner() {

        User owner = user(1L, Role.OWNER);

        owner.setEmail("owner@test.com");

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        return owner;
    }

    private User mockStaff() {

        User staff = user(2L, Role.COLLECTOR);

        staff.setPassword("old-password-hash");

        when(userRepository.lockByUserId(2L))
                .thenReturn(Optional.of(staff));

        return staff;
    }

    private String hash(String token) throws Exception {

        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256")
                        .digest(
                                token.getBytes(
                                        StandardCharsets.US_ASCII
                                )
                        )
        );
    }

    @Test
    void ownerCanRequestPasswordReset() throws Exception {

        User owner = mockOwner();

        mockStaff();

        service.invite(2L, "owner@test.com");

        ArgumentCaptor<StaffPasswordReset> resetCaptor =
                ArgumentCaptor.forClass(StaffPasswordReset.class);

        verify(resetRepository)
                .saveAndFlush(resetCaptor.capture());

        ArgumentCaptor<String> messageCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(smsGateway).sendSms(
                eq("0771234567"),
                messageCaptor.capture()
        );

        var matcher = Pattern.compile("[a-f0-9]{64}")
                .matcher(messageCaptor.getValue());

        assertTrue(matcher.find());

        String token = matcher.group();

        StaffPasswordReset saved =
                resetCaptor.getValue();

        assertEquals(hash(token), saved.tokenHash);

        assertNotEquals(token, saved.tokenHash);

        assertTrue(saved.expiresAt.isAfter(Instant.now()));

        verify(auditService).record(
                owner,
                AuditAction.STAFF_RESET_INVITED,
                "USER",
                2L,
                null,
                "Staff password reset invited"
        );
    }

    @Test
    void managerCannotRequestPasswordReset() {

        when(userRepository.findByEmail("manager@test.com"))
                .thenReturn(
                        Optional.of(user(1L, Role.MANAGER))
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.invite(
                                2L,
                                "manager@test.com"
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(smsGateway);
    }

    @Test
    void ownerCannotResetBorrowerPassword() {

        mockOwner();

        when(userRepository.lockByUserId(2L))
                .thenReturn(
                        Optional.of(user(2L, Role.BORROWER))
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.invite(
                                2L,
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verifyNoInteractions(smsGateway);
    }

    @Test
    void mockProviderCannotSendResetCode() {

        mockOwner();
        mockStaff();

        StaffPasswordResetService mockService =
                new StaffPasswordResetService(
                        userRepository,
                        resetRepository,
                        passwordEncoder,
                        smsGateway,
                        auditService,
                        "mock",
                        true
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> mockService.invite(
                                2L,
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        verifyNoInteractions(smsGateway);
        verifyNoInteractions(resetRepository);
    }

    @Test
    void disabledResetCannotSendSms() {

        mockOwner();
        mockStaff();

        StaffPasswordResetService disabledService =
                new StaffPasswordResetService(
                        userRepository,
                        resetRepository,
                        passwordEncoder,
                        smsGateway,
                        auditService,
                        "notify",
                        false
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> disabledService.invite(
                                2L,
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );

        verifyNoInteractions(smsGateway);
    }

    @Test
    void repeatedInvitationIsRateLimited() {

        mockOwner();
        mockStaff();

        StaffPasswordReset reset =
                new StaffPasswordReset();

        reset.userId = 2L;
        reset.expiresAt = Instant.now().plusSeconds(600);

        when(resetRepository.findById(2L))
                .thenReturn(Optional.of(reset));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.invite(
                                2L,
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                exception.getStatusCode()
        );

        verifyNoInteractions(smsGateway);
    }

    @Test
    void validTokenCanResetPasswordOnlyOnce()
            throws Exception {

        String token = "a".repeat(64);
        String tokenHash = hash(token);

        User staff = mockStaff();

        StaffPasswordReset reset =
                new StaffPasswordReset();

        reset.userId = 2L;
        reset.tokenHash = tokenHash;
        reset.expiresAt = Instant.now().plusSeconds(600);

        when(resetRepository.findUserIdByHash(tokenHash))
                .thenReturn(
                        Optional.of(2L),
                        Optional.empty()
                );

        when(resetRepository.lockByUserId(2L))
                .thenReturn(Optional.of(reset));

        when(passwordEncoder.encode("NewPassword123!"))
                .thenReturn("new-password-hash");

        service.complete(token, "NewPassword123!");

        assertEquals(
                "new-password-hash",
                staff.getPassword()
        );

        verify(resetRepository).delete(reset);

        verify(auditService).record(
                staff,
                AuditAction.STAFF_PASSWORD_RESET,
                "USER",
                2L,
                null,
                "Staff password reset completed"
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.complete(
                                token,
                                "AnotherPassword123!"
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void expiredTokenCannotResetPassword()
            throws Exception {

        String token = "b".repeat(64);
        String tokenHash = hash(token);

        User staff = mockStaff();

        StaffPasswordReset reset =
                new StaffPasswordReset();

        reset.userId = 2L;
        reset.tokenHash = tokenHash;
        reset.expiresAt = Instant.now().minusSeconds(1);

        when(resetRepository.findUserIdByHash(tokenHash))
                .thenReturn(Optional.of(2L));

        when(resetRepository.lockByUserId(2L))
                .thenReturn(Optional.of(reset));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.complete(
                                token,
                                "NewPassword123!"
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(
                "old-password-hash",
                staff.getPassword()
        );

        verifyNoInteractions(passwordEncoder);
    }
}