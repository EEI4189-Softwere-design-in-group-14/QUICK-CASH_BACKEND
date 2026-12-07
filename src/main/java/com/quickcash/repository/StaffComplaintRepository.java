package com.quickcash.repository;

import com.quickcash.entity.StaffComplaint;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StaffComplaintRepository
        extends JpaRepository<StaffComplaint, Long> {

    List<StaffComplaint> findAllByOrderByIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM StaffComplaint c WHERE c.id = :id")
    Optional<StaffComplaint> lockById(@Param("id") Long id);
}