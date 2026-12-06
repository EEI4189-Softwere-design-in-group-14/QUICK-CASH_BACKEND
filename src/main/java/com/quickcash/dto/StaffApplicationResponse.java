package com.quickcash.dto;

import com.quickcash.entity.Role;
import com.quickcash.entity.StaffApplication;

import java.time.Instant;

public record StaffApplicationResponse(

        Long id,
        String fullName,
        String email,
        String phone,
        String maskedNic,
        Role requestedRole,
        StaffApplication.Status status,
        Instant submittedAt,
        Instant reviewedAt,
        Long reviewerId,
        String reason,
        Long approvedUserId

) {

    public static StaffApplicationResponse from(
            StaffApplication application
    ) {
        return new StaffApplicationResponse(
                application.id,
                application.fullName,
                application.email,
                application.phone,
                "****" + application.nic.substring(
                        application.nic.length() - 4
                ),
                application.requestedRole,
                application.status,
                application.submittedAt,
                application.reviewedAt,
                application.reviewerId,
                application.reason,
                application.approvedUserId
        );
    }
}