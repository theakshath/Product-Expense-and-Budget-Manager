package com.expensemanager.repository;

import com.expensemanager.entity.BillReminderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillReminderRepository extends JpaRepository<BillReminderEntity, UUID> {
    @Query("SELECT b FROM BillReminderEntity b JOIN FETCH b.category WHERE b.user.id = :userId ORDER BY b.paid ASC, b.dueDate ASC")
    List<BillReminderEntity> findAllByUserIdWithCategory(@Param("userId") UUID userId);

    Optional<BillReminderEntity> findByIdAndUserId(UUID id, UUID userId);
}
