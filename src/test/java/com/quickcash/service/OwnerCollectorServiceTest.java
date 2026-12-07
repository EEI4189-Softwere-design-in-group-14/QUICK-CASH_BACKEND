package com.quickcash.service;

import com.quickcash.dto.CreateManagerRequest;
import com.quickcash.dto.UpdateManagerStatusRequest;
import com.quickcash.entity.*;
import com.quickcash.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OwnerCollectorServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private AuditService auditService;
    private OwnerCollectorService service;

    private User owner;
    private User collector;

    @BeforeEach
    void setup() {

        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        auditService = mock(AuditService.class);

        service = new OwnerCollectorService(
                userRepository,
                passwordEncoder,
                auditService
        );

        owner = new User();
        owner.setUserId(1L);
        owner.setEmail("owner@test.com");
        owner.setRole(Role.OWNER);
        owner.setStatus(UserStatus.ACTIVE);

        collector = new User();
        collector.setUserId(2L);
        collector.setFullName("Test Collector");
        collector.setEmail("collector@test.com");
        collector.setPhone("0771234567");
        collector.setRole(Role.COLLECTOR);
        collector.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));
    }

    @Test
    void ownerCanCreateCollector() {

        CreateManagerRequest request =
                new CreateManagerRequest(
                        "Test Collector",
                        "collector@test.com",
                        "0771234567",
                        "TestPassword123!"
                );

        when(passwordEncoder.encode(request.password()))
                .thenReturn("encoded-password");

        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setUserId(2L);
                    return user;
                });

        var result = service.createCollector(
                request,
                "owner@test.com"
        );

        assertEquals("COLLECTOR", result.role());
        assertEquals("ACTIVE", result.status());

        verify(userRepository).saveAndFlush(
                argThat(user ->
                        "encoded-password".equals(user.getPassword()))
        );
    }

    @Test
    void ownerCanViewCollectors() {

        when(userRepository.findByRoleOrderByUserIdAsc(
                Role.COLLECTOR))
                .thenReturn(List.of(collector));

        var result = service.getAllCollectors("owner@test.com");

        assertEquals(1, result.size());
        assertEquals("COLLECTOR", result.getFirst().role());
    }

    @Test
    void ownerCanSuspendCollector() {

        when(userRepository.lockByUserId(2L))
                .thenReturn(Optional.of(collector));

        when(userRepository.save(collector))
                .thenReturn(collector);

        var result = service.updateCollectorStatus(
                2L,
                new UpdateManagerStatusRequest(UserStatus.SUSPENDED),
                "owner@test.com"
        );

        assertEquals("SUSPENDED", result.status());

        verify(auditService).record(
                eq(owner),
                eq(AuditAction.COLLECTOR_DEACTIVATED),
                eq("USER"),
                eq(2L),
                eq("collector@test.com"),
                anyString()
        );
    }

    @Test
    void ownerCanReactivateCollector() {

        collector.setStatus(UserStatus.SUSPENDED);

        when(userRepository.lockByUserId(2L))
                .thenReturn(Optional.of(collector));

        when(userRepository.save(collector))
                .thenReturn(collector);

        var result = service.updateCollectorStatus(
                2L,
                new UpdateManagerStatusRequest(UserStatus.ACTIVE),
                "owner@test.com"
        );

        assertEquals("ACTIVE", result.status());
    }

    @Test
    void duplicateEmailIsRejected() {

        when(userRepository.existsByEmail("collector@test.com"))
                .thenReturn(true);

        CreateManagerRequest request =
                new CreateManagerRequest(
                        "Test Collector",
                        "collector@test.com",
                        "0771234567",
                        "TestPassword123!"
                );

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createCollector(
                        request, "owner@test.com")
        );

        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void managerCannotAccessOwnerFunctions() {

        owner.setRole(Role.MANAGER);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getAllCollectors("owner@test.com")
        );

        assertEquals(403, exception.getStatusCode().value());
    }

    @Test
    void cannotSuspendOwnerAccount() {

        when(userRepository.lockByUserId(1L))
                .thenReturn(Optional.of(owner));

        assertThrows(
                ResponseStatusException.class,
                () -> service.updateCollectorStatus(
                        1L,
                        new UpdateManagerStatusRequest(
                                UserStatus.SUSPENDED),
                        "owner@test.com"
                )
        );

        assertEquals(UserStatus.ACTIVE, owner.getStatus());
    }
}