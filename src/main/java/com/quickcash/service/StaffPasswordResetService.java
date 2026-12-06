package com.quickcash.service;

import com.quickcash.entity.*;
import com.quickcash.repository.StaffPasswordResetRepository;
import com.quickcash.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;

@Service
public class StaffPasswordResetService {

    private final UserRepository userRepository;
    private final StaffPasswordResetRepository resetRepository;
    private final PasswordEncoder passwordEncoder;
    private final SmsGateway smsGateway;
    private final AuditService auditService;
    private final String smsProvider;
    private final boolean resetEnabled;

    private final SecureRandom random = new SecureRandom();

    public StaffPasswordResetService(
            UserRepository userRepository,
            StaffPasswordResetRepository resetRepository,
            PasswordEncoder passwordEncoder,
            SmsGateway smsGateway,
            AuditService auditService,

            @Value("${quickcash.sms.provider:mock}")
            String smsProvider,

            @Value("${quickcash.staff-password-reset.enabled:false}")
            boolean resetEnabled
    ) {
        this.userRepository = userRepository;
        this.resetRepository = resetRepository;
        this.passwordEncoder = passwordEncoder;
        this.smsGateway = smsGateway;
        this.auditService = auditService;
        this.smsProvider = smsProvider;
        this.resetEnabled = resetEnabled;
    }

    private boolean isStaff(User user) {

        return user.getRole() == Role.MANAGER ||
                user.getRole() == Role.COLLECTOR;
    }

    private String hashToken(String token) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    digest.digest(
                            token.getBytes(StandardCharsets.US_ASCII)
                    )
            );

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "Cannot hash reset token"
            );
        }
    }

    private ResponseStatusException invalidToken() {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid or expired reset code"
        );
    }

    @Transactional
    public void invite(Long staffId, String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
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

        User staff = userRepository.lockByUserId(staffId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Staff member not found"
                ));

        if (!isStaff(staff) ||
                staff.getStatus() != UserStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only active staff can reset passwords"
            );
        }

        if (!resetEnabled ||
                "mock".equalsIgnoreCase(smsProvider) ||
                smsGateway instanceof MockSmsGateway) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Real password reset delivery is not enabled"
            );
        }

        Instant now = Instant.now();

        StaffPasswordReset reset =
                resetRepository.findById(staffId)
                        .orElseGet(StaffPasswordReset::new);

        if (reset.expiresAt != null &&
                reset.expiresAt.minusSeconds(540).isAfter(now)) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Please wait before requesting another reset"
            );
        }

        byte[] bytes = new byte[32];

        random.nextBytes(bytes);

        String token = HexFormat.of().formatHex(bytes);

        reset.userId = staffId;
        reset.tokenHash = hashToken(token);
        reset.expiresAt = now.plusSeconds(600);

        resetRepository.saveAndFlush(reset);

        try {

            smsGateway.sendSms(
                    staff.getPhone(),
                    "QuickCash reset code: " + token +
                            ". Valid for 10 minutes. Do not share."
            );

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Reset invitation delivery failed"
            );
        }

        auditService.record(
                owner,
                AuditAction.STAFF_RESET_INVITED,
                "USER",
                staffId,
                null,
                "Staff password reset invited"
        );
    }

    @Transactional
    public void complete(String token, String newPassword) {

        if (newPassword.getBytes(
                StandardCharsets.UTF_8
        ).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password exceeds 72 UTF-8 bytes"
            );
        }

        String hash = hashToken(token);

        Long staffId =
                resetRepository.findUserIdByHash(hash)
                        .orElseThrow(this::invalidToken);

        User staff =
                userRepository.lockByUserId(staffId)
                        .orElseThrow(this::invalidToken);

        StaffPasswordReset reset =
                resetRepository.lockByUserId(staffId)
                        .orElseThrow(this::invalidToken);

        if (!isStaff(staff) ||
                staff.getStatus() != UserStatus.ACTIVE ||
                !reset.tokenHash.equals(hash) ||
                !reset.expiresAt.isAfter(Instant.now())) {

            throw invalidToken();
        }

        staff.setPassword(
                passwordEncoder.encode(newPassword)
        );

        resetRepository.delete(reset);

        auditService.record(
                staff,
                AuditAction.STAFF_PASSWORD_RESET,
                "USER",
                staffId,
                null,
                "Staff password reset completed"
        );
    }
}