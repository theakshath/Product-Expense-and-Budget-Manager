package com.expensemanager.repository;

import com.expensemanager.entity.TransactionEntity;
import com.expensemanager.model.Transaction.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<TransactionEntity, UUID> {
    @Query("SELECT t FROM TransactionEntity t JOIN FETCH t.category WHERE t.user.id = :userId ORDER BY t.txDate DESC, t.createdAt DESC")
    List<TransactionEntity> findAllByUserIdWithCategory(@Param("userId") UUID userId);

    Optional<TransactionEntity> findByIdAndUserId(UUID id, UUID userId);

    long countByUserIdAndCategoryId(UUID userId, UUID categoryId);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM TransactionEntity t WHERE t.user.id = :userId AND t.type = :type AND t.category.id = :categoryId AND t.txDate >= :startDate AND t.txDate <= :endDate")
    BigDecimal sumAmountByUserAndTypeAndCategoryBetween(
            @Param("userId") UUID userId,
            @Param("type") TransactionType type,
            @Param("categoryId") UUID categoryId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    boolean existsByUserIdAndTxDateAndTypeAndCategoryIdAndAmountAndDescriptionIgnoreCase(
            UUID userId, LocalDate txDate, TransactionType type, UUID categoryId, BigDecimal amount, String description
    );
}
