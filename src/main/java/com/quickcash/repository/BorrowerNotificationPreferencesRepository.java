package com.quickcash.repository;

import com.quickcash.entity.BorrowerNotificationPreferences;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BorrowerNotificationPreferencesRepository extends JpaRepository<BorrowerNotificationPreferences,Long> {
    Optional<BorrowerNotificationPreferences> findByUser_UserId(Long userId);
}
