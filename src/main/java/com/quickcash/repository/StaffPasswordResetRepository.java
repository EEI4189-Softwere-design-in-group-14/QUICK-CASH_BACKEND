package com.quickcash.repository;

import com.quickcash.entity.StaffPasswordReset;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StaffPasswordResetRepository
        extends JpaRepository<StaffPasswordReset, Long> {

    @Query("""
            SELECT r.userId
            FROM StaffPasswordReset r
            WHERE r.tokenHash = :hash
            """)
    Optional<Long> findUserIdByHash(
            @Param("hash") String hash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM StaffPasswordReset r
            WHERE r.userId = :id
            """)
    Optional<StaffPasswordReset> lockByUserId(
            @Param("id") Long id
    );
}