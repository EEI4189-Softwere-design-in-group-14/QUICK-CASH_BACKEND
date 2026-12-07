package com.quickcash.repository;

import com.quickcash.entity.StaffApplication;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StaffApplicationRepository
        extends JpaRepository<StaffApplication, Long> {

    List<StaffApplication> findAllByOrderByIdDesc();

    boolean existsByEmailOrPhoneOrNic(
            String email,
            String phone,
            String nic
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM StaffApplication a WHERE a.id = :id")
    Optional<StaffApplication> lockById(@Param("id") Long id);
}