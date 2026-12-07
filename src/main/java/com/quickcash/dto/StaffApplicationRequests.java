package com.quickcash.dto;

import com.quickcash.entity.Role;
import com.quickcash.entity.StaffApplication;
import jakarta.validation.constraints.*;

public final class StaffApplicationRequests {

    private StaffApplicationRequests() {
    }

    public record Apply(

            @NotBlank
            @Size(max = 100)
            String fullName,

            @NotBlank
            @Email
            @Size(max = 254)
            String email,

            @NotBlank
            @Pattern(regexp = "^(?:\\+94|0)\\d{9}$")
            String phone,

            @NotBlank
            @Pattern(regexp = "^(?:[0-9]{9}[vVxX]|[0-9]{12})$")
            String nic,

            @NotNull
            Role requestedRole,

            @NotBlank
            @Size(min = 12, max = 72)
            String password
    ) {
    }

    public record Decision(

            @NotNull
            StaffApplication.Status status,

            @NotBlank
            @Size(max = 500)
            String reason,

            boolean identityVerified
    ) {
    }
}