package com.quickcash.repository;

import com.quickcash.entity.BorrowerComplaint;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BorrowerComplaintRepository extends JpaRepository<BorrowerComplaint,Long> {
    List<BorrowerComplaint> findByUser_UserIdOrderByComplaintIdDesc(Long userId);
    Optional<BorrowerComplaint> findByComplaintIdAndUser_UserId(Long complaintId,Long userId);
}
