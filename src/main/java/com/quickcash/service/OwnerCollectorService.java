package com.quickcash.service;

import com.quickcash.dto.CreateManagerRequest;
import com.quickcash.dto.ManagerResponse;
import com.quickcash.dto.UpdateManagerStatusRequest;
import com.quickcash.entity.AuditAction;
import com.quickcash.entity.Role;
import com.quickcash.entity.User;
import com.quickcash.entity.UserStatus;
import com.quickcash.repository.UserRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Service
public class OwnerCollectorService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public OwnerCollectorService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    private User requireOwner(String email) {

        User owner = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Owner account required"
                ));

        if (owner.getRole() != Role.OWNER
                || owner.getStatus() != UserStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Active owner account required"
            );
        }

        return owner;
    }

    // List all collectors

    @Transactional(readOnly = true)
    public List<ManagerResponse> getAllCollectors(String ownerEmail) {

        requireOwner(ownerEmail);

        return userRepository
                .findByRoleOrderByUserIdAsc(Role.COLLECTOR)
                .stream()
                .map(ManagerResponse::from)
                .toList();
    }

    // Create collector account

    @Transactional
    public ManagerResponse createCollector(
            CreateManagerRequest request,
            String ownerEmail
    ) {

        User owner = requireOwner(ownerEmail);

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        String phone = request.phone().trim();

        if (email.length() > 254) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email is too long"
            );
        }

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
            );
        }

        if (userRepository.existsByPhone(phone)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Phone number is already registered"
            );
        }

        if (request.password()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password exceeds 72 UTF-8 bytes"
            );
        }

        User collector = new User();

        collector.setFullName(request.fullName().trim());
        collector.setEmail(email);
        collector.setPhone(phone);

        collector.setPassword(
                passwordEncoder.encode(request.password())
        );

        collector.setRole(Role.COLLECTOR);
        collector.setStatus(UserStatus.ACTIVE);

        User savedCollector;

        try {
            savedCollector = userRepository.saveAndFlush(collector);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Collector account already exists"
            );
        }

        auditService.record(
                owner,
                AuditAction.COLLECTOR_CREATED,
                "USER",
                savedCollector.getUserId(),
                savedCollector.getEmail(),
                "Collector account created by owner"
        );

        return ManagerResponse.from(savedCollector);
    }

    // Suspend or reactivate collector

    @Transactional
    public ManagerResponse updateCollectorStatus(
            Long collectorId,
            UpdateManagerStatusRequest request,
            String ownerEmail
    ) {

        User owner = requireOwner(ownerEmail);

        User collector = userRepository.lockByUserId(collectorId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Collector not found"
                ));

        if (collector.getRole() != Role.COLLECTOR) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Collector not found"
            );
        }

        UserStatus newStatus = request.status();

        if (newStatus != UserStatus.ACTIVE
                && newStatus != UserStatus.SUSPENDED) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only ACTIVE or SUSPENDED is allowed"
            );
        }

        if (collector.getStatus() != UserStatus.ACTIVE
                && collector.getStatus() != UserStatus.SUSPENDED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Use the staff approval workflow"
            );
        }

        if (collector.getStatus() == newStatus) {
            return ManagerResponse.from(collector);
        }

        collector.setStatus(newStatus);

        User savedCollector = userRepository.save(collector);

        AuditAction action =
                newStatus == UserStatus.ACTIVE
                        ? AuditAction.COLLECTOR_ACTIVATED
                        : AuditAction.COLLECTOR_DEACTIVATED;

        auditService.record(
                owner,
                action,
                "USER",
                savedCollector.getUserId(),
                savedCollector.getEmail(),
                "Collector status changed to " + newStatus
        );

        return ManagerResponse.from(savedCollector);
    }
}