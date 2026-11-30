
package com.quickcash.repository;

import com.quickcash.entity.Borrower;
import com.quickcash.entity.BorrowerStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BorrowerRepository
        extends JpaRepository<Borrower, Long> {

    Optional<Borrower> findByUserUserId(Long userId);

    Optional<Borrower> findByNic(String nic);

    Optional<Borrower> findByBorrowerCode(
            String borrowerCode
    );

    boolean existsByNic(String nic);

    List<Borrower> findByStatus(
            BorrowerStatus status
    );

    long countByStatus(BorrowerStatus status);

    // Lock borrower during approval or rejection.

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT b FROM Borrower b
            WHERE b.borrowerId = :borrowerId
            """)
    Optional<Borrower> findByIdForUpdate(
            @Param("borrowerId") Long borrowerId
    );

    // Lock borrower before creating a loan application.

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT b FROM Borrower b
            WHERE b.user.userId = :userId
            """)
    Optional<Borrower> findByUserIdForUpdate(
            @Param("userId") Long userId
    );
}
