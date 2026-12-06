package com.quickcash.service;

import com.quickcash.dto.StaffComplaintRequests;
import com.quickcash.dto.StaffComplaintResponse;
import com.quickcash.entity.*;
import com.quickcash.repository.StaffComplaintRepository;
import com.quickcash.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffComplaintServiceTest {

    @Mock
    private StaffComplaintRepository complaintRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private StaffComplaintService service;

    @BeforeEach
    void setUp() {

        service = new StaffComplaintService(
                complaintRepository,
                userRepository,
                auditService
        );
    }

    private User user(Long id, Role role) {

        User user = new User();

        user.setUserId(id);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);

        return user;
    }

    private User mockOwner() {

        User owner = user(1L, Role.OWNER);

        owner.setEmail("owner@test.com");

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        return owner;
    }

    private StaffComplaint complaint() {

        StaffComplaint complaint = new StaffComplaint();

        complaint.id = 10L;
        complaint.staffUserId = 2L;
        complaint.complainantUserId = 3L;
        complaint.category = "Service Complaint";
        complaint.description = "Test complaint";
        complaint.status = StaffComplaint.Status.OPEN;

        return complaint;
    }

    private StaffComplaintRequests.Create createRequest() {

        return new StaffComplaintRequests.Create(
                2L,
                3L,
                "Service Complaint",
                "Test complaint",
                "TEST-EVIDENCE-01"
        );
    }

    @Test
    void ownerCanCreateComplaint() {

        User owner = mockOwner();

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user(2L, Role.COLLECTOR)));

        when(userRepository.findById(3L))
                .thenReturn(Optional.of(user(3L, Role.BORROWER)));

        when(complaintRepository.saveAndFlush(
                any(StaffComplaint.class)
        )).thenAnswer(invocation -> {

            StaffComplaint complaint =
                    invocation.getArgument(0);

            complaint.id = 10L;

            return complaint;
        });

        StaffComplaintResponse result =
                service.create(createRequest(), "owner@test.com");

        assertEquals(10L, result.id());

        assertEquals(
                StaffComplaint.Status.OPEN,
                result.status()
        );

        verify(auditService).record(
                owner,
                AuditAction.STAFF_COMPLAINT_CREATED,
                "STAFF_COMPLAINT",
                10L,
                null,
                "Staff complaint created"
        );
    }

    @Test
    void complaintAgainstBorrowerIsRejected() {

        mockOwner();

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user(2L, Role.BORROWER)));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.create(
                                createRequest(),
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(complaintRepository);
    }

    @Test
    void unknownComplainantIsRejected() {

        mockOwner();

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(user(2L, Role.COLLECTOR)));

        when(userRepository.findById(3L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.create(
                                createRequest(),
                                "owner@test.com"
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void ownerCanFilterComplaints() {

        mockOwner();

        StaffComplaint open = complaint();

        StaffComplaint resolved = complaint();

        resolved.id = 11L;
        resolved.status = StaffComplaint.Status.RESOLVED;

        when(complaintRepository.findAllByOrderByIdDesc())
                .thenReturn(List.of(resolved, open));

        List<StaffComplaintResponse> result =
                service.getComplaints(
                        "owner@test.com",
                        StaffComplaint.Status.OPEN
                );

        assertEquals(1, result.size());
        assertEquals(10L, result.getFirst().id());
    }

    @Test
    void ownerCanResolveComplaint() {

        User owner = mockOwner();

        StaffComplaint complaint = complaint();

        when(complaintRepository.lockById(10L))
                .thenReturn(Optional.of(complaint));

        when(complaintRepository.save(complaint))
                .thenReturn(complaint);

        StaffComplaintResponse result =
                service.review(
                        10L,
                        new StaffComplaintRequests.Review(
                                StaffComplaint.Status.RESOLVED,
                                "Issue resolved"
                        ),
                        "owner@test.com"
                );

        assertEquals(
                StaffComplaint.Status.RESOLVED,
                result.status()
        );

        assertEquals(1L, result.reviewerId());
        assertNotNull(result.reviewedAt());

        verify(auditService).record(
                owner,
                AuditAction.STAFF_COMPLAINT_REVIEWED,
                "STAFF_COMPLAINT",
                10L,
                null,
                "Complaint changed to RESOLVED"
        );
    }

    @Test
    void resolvedComplaintCannotBeReopened() {

        mockOwner();

        StaffComplaint complaint = complaint();

        complaint.status = StaffComplaint.Status.RESOLVED;

        when(complaintRepository.lockById(10L))
                .thenReturn(Optional.of(complaint));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.review(
                                10L,
                                new StaffComplaintRequests.Review(
                                        StaffComplaint.Status.INVESTIGATING,
                                        "Reopen test"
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
    void sameStatusCannotBeSubmittedAgain() {

        mockOwner();

        when(complaintRepository.lockById(10L))
                .thenReturn(Optional.of(complaint()));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.review(
                                10L,
                                new StaffComplaintRequests.Review(
                                        StaffComplaint.Status.OPEN,
                                        "Invalid transition"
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
    void managerCannotViewComplaints() {

        when(userRepository.findByEmail("manager@test.com"))
                .thenReturn(Optional.of(user(2L, Role.MANAGER)));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.getComplaints(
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