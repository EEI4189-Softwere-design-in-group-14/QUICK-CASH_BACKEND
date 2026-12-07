package com.quickcash.repository;

import com.quickcash.entity.BorrowerComplaintEvidence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BorrowerComplaintEvidenceRepository extends JpaRepository<BorrowerComplaintEvidence,Long> {
    List<BorrowerComplaintEvidence> findByComplaint_ComplaintIdOrderByEvidenceIdAsc(Long complaintId);
    Optional<BorrowerComplaintEvidence> findByEvidenceIdAndComplaint_ComplaintId(Long evidenceId,Long complaintId);
}
