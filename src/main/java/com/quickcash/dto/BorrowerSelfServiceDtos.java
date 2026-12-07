package com.quickcash.dto;

import com.quickcash.entity.Borrower;
import com.quickcash.entity.BorrowerNotificationPreferences;
import jakarta.validation.constraints.*;

public final class BorrowerSelfServiceDtos {
    private BorrowerSelfServiceDtos() {}
    public record Profile(Long borrowerId,String borrowerCode,String fullName,String email,
                          String phone,String maskedNic,String address,String occupation,String status) {
        public static Profile from(Borrower b) {
            String nic=b.getNic();
            String masked=nic==null?null:"****"+nic.substring(Math.max(0,nic.length()-4));
            return new Profile(b.getBorrowerId(),b.getBorrowerCode(),b.getUser().getFullName(),
                    b.getUser().getEmail(),b.getUser().getPhone(),masked,b.getAddress(),
                    b.getOccupation(),b.getStatus().name());
        }
    }
    public record UpdateProfile(
            @NotBlank @Pattern(regexp="^(?:\\+94|0)\\d{9}$") String phone,
            @NotBlank @Size(min=5,max=250) String address,
            @Size(max=100) String occupation,
            @NotBlank String currentPassword) {}
    public record ChangePassword(@NotBlank String currentPassword,
                                 @NotBlank @Size(min=12,max=72) String newPassword) {}
    public record Settings(boolean loanUpdates,boolean paymentReminders,
                           boolean paymentNotifications,boolean smsAlerts) {
        public static Settings from(BorrowerNotificationPreferences p){
            return new Settings(p.isLoanUpdates(),p.isPaymentReminders(),p.isPaymentNotifications(),p.isSmsAlerts());
        }
    }
    public record UpdateSettings(@NotNull Boolean loanUpdates,
                                 @NotNull Boolean paymentReminders,
                                 @NotNull Boolean paymentNotifications,
                                 @NotNull Boolean smsAlerts) {}
}
