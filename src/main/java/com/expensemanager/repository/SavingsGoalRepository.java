package com.expensemanager.repository;

import com.expensemanager.entity.SavingsGoalEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoalEntity, UUID> {
    List<SavingsGoalEntity> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<SavingsGoalEntity> findByIdAndUserId(UUID id, UUID userId);
}
