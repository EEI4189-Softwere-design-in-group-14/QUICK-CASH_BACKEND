package com.quickcash.dto;

import jakarta.validation.constraints.*;

public record StaffPasswordResetRequest(

        @NotBlank
        @Pattern(regexp = "[a-f0-9]{64}")
        String token,

        @NotBlank
        @Size(min = 12, max = 72)
        String password

) {
}