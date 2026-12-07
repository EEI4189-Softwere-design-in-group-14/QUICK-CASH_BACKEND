package com.quickcash.dto;

import com.quickcash.entity.BorrowerComplaint;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public final class BorrowerComplaintDtos {
    private BorrowerComplaintDtos() {}
    public record Create(@NotBlank @Size(max=40) String category,
                         @NotBlank @Size(min=5,max=150) String subject,
                         @NotBlank @Size(min=10,max=5000) String description) {}
    public record Evidence(Long evidenceId,String fileName,String contentType,long size) {}
    public record Response(Long complaintId,String category,String subject,String description,
                           String status,String ownerResponse,LocalDateTime createdAt,
                           List<Evidence> evidence) {
        public static Response from(BorrowerComplaint c,List<Evidence> evidence) {
            return new Response(c.getComplaintId(),c.getCategory(),c.getSubject(),
                c.getDescription(),c.getStatus(),c.getOwnerResponse(),c.getCreatedAt(),evidence);
        }
    }
}
