package com.quickcash.dto;

import com.quickcash.entity.StaffComplaint;
import jakarta.validation.constraints.*;

public final class StaffComplaintRequests {

    private StaffComplaintRequests() {
    }

    public record Create(

            @NotNull
            @Positive
            Long staffUserId,

            @NotNull
            @Positive
            Long complainantUserId,

            @NotBlank
            @Size(max = 100)
            String category,

            @NotBlank
            @Size(max = 2000)
            String description,

            @Size(max = 500)
            String evidenceReference

    ) {
    }

    public record Review(

            @NotNull
            StaffComplaint.Status status,

            @NotBlank
            @Size(max = 1000)
            String reviewNotes

    ) {
    }
}