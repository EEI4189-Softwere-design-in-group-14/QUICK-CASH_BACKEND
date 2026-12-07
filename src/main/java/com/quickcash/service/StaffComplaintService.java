package com.quickcash.service;

import com.quickcash.dto.StaffComplaintRequests;
import com.quickcash.dto.StaffComplaintResponse;
import com.quickcash.entity.*;
import com.quickcash.repository.StaffComplaintRepository;
import com.quickcash.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
@Transactional
public class StaffComplaintService {

    private final StaffComplaintRepository complaintRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public StaffComplaintService(
            StaffComplaintRepository complaintRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.complaintRepository = complaintRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    private User requireOwner(String email) {

        User owner = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Owner required"
                ));

        if (owner.getRole() != Role.OWNER ||
                owner.getStatus() != UserStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Active owner required"
            );
        }

        return owner;
    }

    private User requireUser(Long id) {

        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    public StaffComplaintResponse create(
            StaffComplaintRequests.Create request,
            String ownerEmail
    ) {

        User owner = requireOwner(ownerEmail);

        User staff = requireUser(request.staffUserId());

        if (staff.getRole() != Role.MANAGER &&
                staff.getRole() != Role.COLLECTOR) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Complaint must concern a manager or collector"
            );
        }

        requireUser(request.complainantUserId());

        StaffComplaint complaint = new StaffComplaint();

        complaint.staffUserId = request.staffUserId();
        complaint.complainantUserId = request.complainantUserId();
        complaint.category = request.category().trim();
        complaint.description = request.description().trim();
        complaint.evidenceReference = request.evidenceReference();
        complaint.status = StaffComplaint.Status.OPEN;

        StaffComplaint saved =
                complaintRepository.saveAndFlush(complaint);

        auditService.record(
                owner,
                AuditAction.STAFF_COMPLAINT_CREATED,
                "STAFF_COMPLAINT",
                saved.id,
                null,
                "Staff complaint created"
        );

        return StaffComplaintResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<StaffComplaintResponse> getComplaints(
            String ownerEmail,
            StaffComplaint.Status status
    ) {

        requireOwner(ownerEmail);

        return complaintRepository.findAllByOrderByIdDesc()
                .stream()
                .filter(complaint ->
                        status == null ||
                                complaint.status == status
                )
                .map(StaffComplaintResponse::from)
                .toList();
    }

    public StaffComplaintResponse review(
            Long complaintId,
            StaffComplaintRequests.Review request,
            String ownerEmail
    ) {

        User owner = requireOwner(ownerEmail);

        StaffComplaint complaint =
                complaintRepository.lockById(complaintId)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Complaint not found"
                                )
                        );

        if (complaint.status == StaffComplaint.Status.RESOLVED ||
                complaint.status == StaffComplaint.Status.DISMISSED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Complaint has already been closed"
            );
        }

        if (request.status() == StaffComplaint.Status.OPEN ||
                request.status() == complaint.status) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid complaint status transition"
            );
        }

        complaint.status = request.status();
        complaint.reviewNotes = request.reviewNotes().trim();
        complaint.reviewedAt = Instant.now();
        complaint.reviewerId = owner.getUserId();

        StaffComplaint saved =
                complaintRepository.save(complaint);

        auditService.record(
                owner,
                AuditAction.STAFF_COMPLAINT_REVIEWED,
                "STAFF_COMPLAINT",
                saved.id,
                null,
                "Complaint changed to " + saved.status
        );

        return StaffComplaintResponse.from(saved);
    }
}