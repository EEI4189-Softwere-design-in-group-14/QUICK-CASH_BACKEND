package com.quickcash.service;

import com.quickcash.dto.StaffApplicationRequests;
import com.quickcash.dto.StaffApplicationResponse;
import com.quickcash.entity.*;
import com.quickcash.repository.BorrowerRepository;
import com.quickcash.repository.StaffApplicationRepository;
import com.quickcash.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffApplicationServiceTest {

    @Mock
    private StaffApplicationRepository applicationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BorrowerRepository borrowerRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    private StaffApplicationService service;

    @BeforeEach
    void setUp() {
        service = new StaffApplicationService(
                applicationRepository,
                userRepository,
                borrowerRepository,
                passwordEncoder,
                auditService
        );
    }

    private User mockOwner() {

        User owner = new User();

        owner.setUserId(1L);
        owner.setEmail("owner@test.com");
        owner.setRole(Role.OWNER);
        owner.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        return owner;
    }

    private StaffApplication application() {

        StaffApplication application = new StaffApplication();

        application.id = 10L;
        application.fullName = "Test Collector";
        application.email = "staff@test.com";
        application.phone = "0771234567";
        application.nic = "200012345678";
        application.requestedRole = Role.COLLECTOR;
        application.passwordHash = "encoded-password";
        application.status = StaffApplication.Status.PENDING;

        return application;
    }

    private StaffApplicationRequests.Apply request(Role role) {

        return new StaffApplicationRequests.Apply(
                "Test Collector",
                "staff@test.com",
                "0771234567",
                "200012345678",
                role,
                "TestPassword123!"
        );
    }

    @Test
    void submitCreatesPendingApplication() {

        when(passwordEncoder.encode("TestPassword123!"))
                .thenReturn("encoded-password");

        when(applicationRepository.saveAndFlush(
                any(StaffApplication.class)
        )).thenAnswer(invocation -> {

            StaffApplication application =
                    invocation.getArgument(0);

            application.id = 10L;

            return application;
        });

        StaffApplicationResponse result =
                service.submit(request(Role.COLLECTOR));

        assertEquals(10L, result.id());

        assertEquals(
                StaffApplication.Status.PENDING,
                result.status()
        );

        assertEquals("****5678", result.maskedNic());

        verify(userRepository, never())
                .saveAndFlush(any(User.class));
    }

    @Test
    void duplicateEmailIsRejected() {

        when(userRepository.existsByEmail("staff@test.com"))
                .thenReturn(true);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.submit(
                                request(Role.COLLECTOR)
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void ownerRoleCannotBeRequested() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.submit(
                                request(Role.OWNER)
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void ownerCanApproveApplication() {

        User owner = mockOwner();

        StaffApplication application = application();

        when(applicationRepository.lockById(10L))
                .thenReturn(Optional.of(application));

        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> {

                    User user = invocation.getArgument(0);

                    user.setUserId(20L);

                    assertEquals(Role.COLLECTOR, user.getRole());
                    assertEquals(UserStatus.ACTIVE, user.getStatus());
                    assertEquals("encoded-password", user.getPassword());

                    return user;
                });

        when(applicationRepository.save(application))
                .thenReturn(application);

        StaffApplicationResponse result = service.decide(
                10L,
                new StaffApplicationRequests.Decision(
                        StaffApplication.Status.APPROVED,
                        "Identity verified",
                        true
                ),
                "owner@test.com"
        );

        assertEquals(
                StaffApplication.Status.APPROVED,
                result.status()
        );

        assertEquals(20L, result.approvedUserId());
        assertNull(application.passwordHash);

        verify(auditService).record(
                owner,
                AuditAction.STAFF_APPLICATION_APPROVED,
                "STAFF_APPLICATION",
                10L,
                null,
                "Staff application APPROVED"
        );
    }

    @Test
    void ownerCanRejectApplication() {

        User owner = mockOwner();

        StaffApplication application = application();

        when(applicationRepository.lockById(10L))
                .thenReturn(Optional.of(application));

        when(applicationRepository.save(application))
                .thenReturn(application);

        StaffApplicationResponse result = service.decide(
                10L,
                new StaffApplicationRequests.Decision(
                        StaffApplication.Status.REJECTED,
                        "Invalid documents",
                        false
                ),
                "owner@test.com"
        );

        assertEquals(
                StaffApplication.Status.REJECTED,
                result.status()
        );

        assertNull(application.passwordHash);
        assertNull(result.approvedUserId());

        verify(userRepository, never())
                .saveAndFlush(any(User.class));

        verify(auditService).record(
                owner,
                AuditAction.STAFF_APPLICATION_REJECTED,
                "STAFF_APPLICATION",
                10L,
                null,
                "Staff application REJECTED"
        );
    }

    @Test
    void cannotApproveWithoutIdentityVerification() {

        mockOwner();

        when(applicationRepository.lockById(10L))
                .thenReturn(Optional.of(application()));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.decide(
                                10L,
                                new StaffApplicationRequests.Decision(
                                        StaffApplication.Status.APPROVED,
                                        "Pending verification",
                                        false
                                ),
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(userRepository, never())
                .saveAndFlush(any(User.class));
    }

    @Test
    void reviewedApplicationCannotBeApprovedAgain() {

        mockOwner();

        StaffApplication application = application();

        application.status = StaffApplication.Status.APPROVED;

        when(applicationRepository.lockById(10L))
                .thenReturn(Optional.of(application));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.decide(
                                10L,
                                new StaffApplicationRequests.Decision(
                                        StaffApplication.Status.APPROVED,
                                        "Already approved",
                                        true
                                ),
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void managerCannotViewApplications() {

        User manager = new User();

        manager.setRole(Role.MANAGER);
        manager.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmail("manager@test.com"))
                .thenReturn(Optional.of(manager));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.getApplications(
                                "manager@test.com",
                                null
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );
    }
}