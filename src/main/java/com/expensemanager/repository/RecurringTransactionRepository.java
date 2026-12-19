package com.expensemanager.repository;

import com.expensemanager.entity.RecurringTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecurringTransactionRepository extends JpaRepository<RecurringTransactionEntity, UUID> {
    @Query("SELECT r FROM RecurringTransactionEntity r JOIN FETCH r.category WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    List<RecurringTransactionEntity> findAllByUserIdWithCategory(@Param("userId") UUID userId);

    @Query("SELECT r FROM RecurringTransactionEntity r JOIN FETCH r.category JOIN FETCH r.user WHERE r.active = true")
    List<RecurringTransactionEntity> findAllActiveWithCategoryAndUser();

    Optional<RecurringTransactionEntity> findByIdAndUserId(UUID id, UUID userId);
}
