package com.quickcash.dto;

import com.quickcash.entity.StaffComplaint;
import java.time.Instant;

public record StaffComplaintResponse(

        Long id,
        Long staffUserId,
        Long complainantUserId,
        String category,
        String description,
        String evidenceReference,
        StaffComplaint.Status status,
        Instant createdAt,
        Instant reviewedAt,
        Long reviewerId,
        String reviewNotes

) {

    public static StaffComplaintResponse from(
            StaffComplaint complaint
    ) {

        return new StaffComplaintResponse(
                complaint.id,
                complaint.staffUserId,
                complaint.complainantUserId,
                complaint.category,
                complaint.description,
                complaint.evidenceReference,
                complaint.status,
                complaint.createdAt,
                complaint.reviewedAt,
                complaint.reviewerId,
                complaint.reviewNotes
        );
    }
}