package com.quickcash.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public class OtpVerifyRequest {

    @NotBlank(message = "OTP is required")
    @Pattern(
            regexp = "^\\d{6}$",
            message = "OTP must contain exactly 6 digits"
    )
    private String otp;

    @NotNull(message = "Cash handover confirmation is required")
    @AssertTrue(message = "Cash must be handed over before confirmation")
    private Boolean cashHandedOver;

    public OtpVerifyRequest() {
    }

    public String getOtp() {
        return otp;
    }

    public void setOtp(String otp) {
        this.otp = otp;
    }

    public Boolean getCashHandedOver() {
        return cashHandedOver;
    }

    public void setCashHandedOver(Boolean cashHandedOver) {
        this.cashHandedOver = cashHandedOver;
    }
}