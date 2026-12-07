package com.quickcash.service;

import com.quickcash.dto.StaffApplicationRequests;
import com.quickcash.dto.StaffApplicationResponse;
import com.quickcash.entity.*;
import com.quickcash.repository.BorrowerRepository;
import com.quickcash.repository.StaffApplicationRepository;
import com.quickcash.repository.UserRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class StaffApplicationService {

    private final StaffApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final BorrowerRepository borrowerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public StaffApplicationService(
            StaffApplicationRepository applicationRepository,
            UserRepository userRepository,
            BorrowerRepository borrowerRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.borrowerRepository = borrowerRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    private User requireOwner(String email) {

        User owner = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Owner account required"
                ));

        if (owner.getRole() != Role.OWNER ||
                owner.getStatus() != UserStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Active owner account required"
            );
        }

        return owner;
    }

    private boolean isStaffRole(Role role) {
        return role == Role.MANAGER ||
                role == Role.COLLECTOR;
    }

    private void checkDuplicateUser(String email, String phone) {

        if (userRepository.existsByEmail(email) ||
                userRepository.existsByPhone(phone)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email or phone already registered"
            );
        }
    }

    public StaffApplicationResponse submit(
            StaffApplicationRequests.Apply request
    ) {

        if (!isStaffRole(request.requestedRole())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only MANAGER or COLLECTOR roles are allowed"
            );
        }

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        String phone = request.phone().trim();

        String nic = request.nic()
                .trim()
                .toUpperCase(Locale.ROOT);

        checkDuplicateUser(email, phone);

        if (borrowerRepository.existsByNic(nic) ||
                applicationRepository.existsByEmailOrPhoneOrNic(
                        email, phone, nic
                )) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Application or identity already exists"
            );
        }

        if (request.password()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password exceeds 72 UTF-8 bytes"
            );
        }

        StaffApplication application = new StaffApplication();

        application.fullName = request.fullName().trim();
        application.email = email;
        application.phone = phone;
        application.nic = nic;
        application.requestedRole = request.requestedRole();

        application.passwordHash =
                passwordEncoder.encode(request.password());

        application.status = StaffApplication.Status.PENDING;

        try {

            StaffApplication saved =
                    applicationRepository.saveAndFlush(application);

            return StaffApplicationResponse.from(saved);

        } catch (DataIntegrityViolationException exception) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Application already exists"
            );
        }
    }

    @Transactional(readOnly = true)
    public List<StaffApplicationResponse> getApplications(
            String ownerEmail,
            StaffApplication.Status status
    ) {

        requireOwner(ownerEmail);

        return applicationRepository.findAllByOrderByIdDesc()
                .stream()
                .filter(application ->
                        status == null ||
                                application.status == status
                )
                .map(StaffApplicationResponse::from)
                .toList();
    }

    public StaffApplicationResponse decide(
            Long applicationId,
            StaffApplicationRequests.Decision request,
            String ownerEmail
    ) {

        User owner = requireOwner(ownerEmail);

        StaffApplication application =
                applicationRepository.lockById(applicationId)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Application not found"
                                )
                        );

        if (application.status != StaffApplication.Status.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Application has already been reviewed"
            );
        }

        if (request.status() == StaffApplication.Status.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approve or reject the application"
            );
        }

        if (request.status() == StaffApplication.Status.APPROVED) {

            if (!request.identityVerified() ||
                    !isStaffRole(application.requestedRole) ||
                    borrowerRepository.existsByNic(application.nic)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Staff identity must be verified before approval"
                );
            }

            checkDuplicateUser(
                    application.email,
                    application.phone
            );

            User user = new User();

            user.setFullName(application.fullName);
            user.setEmail(application.email);
            user.setPhone(application.phone);
            user.setPassword(application.passwordHash);
            user.setRole(application.requestedRole);
            user.setStatus(UserStatus.ACTIVE);

            try {

                User savedUser =
                        userRepository.saveAndFlush(user);

                application.approvedUserId =
                        savedUser.getUserId();

            } catch (DataIntegrityViolationException exception) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Staff account already exists"
                );
            }
        }

        application.status = request.status();
        application.reviewedAt = Instant.now();
        application.reviewerId = owner.getUserId();
        application.reason = request.reason().trim();

        application.passwordHash = null;

        StaffApplication saved =
                applicationRepository.save(application);

        AuditAction action =
                saved.status == StaffApplication.Status.APPROVED
                        ? AuditAction.STAFF_APPLICATION_APPROVED
                        : AuditAction.STAFF_APPLICATION_REJECTED;

        auditService.record(
                owner,
                action,
                "STAFF_APPLICATION",
                saved.id,
                null,
                "Staff application " + saved.status
        );

        return StaffApplicationResponse.from(saved);
    }
}