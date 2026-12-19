package com.expensemanager.repository;

import com.expensemanager.entity.BudgetEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<BudgetEntity, UUID> {
    @Query("SELECT b FROM BudgetEntity b JOIN FETCH b.category WHERE b.user.id = :userId AND b.budgetMonth = :month ORDER BY b.category.name ASC")
    List<BudgetEntity> findAllByUserIdAndBudgetMonthWithCategory(@Param("userId") UUID userId, @Param("month") String month);

    @Query("SELECT b FROM BudgetEntity b JOIN FETCH b.category WHERE b.user.id = :userId ORDER BY b.budgetMonth DESC, b.category.name ASC")
    List<BudgetEntity> findAllByUserIdWithCategory(@Param("userId") UUID userId);

    Optional<BudgetEntity> findByIdAndUserId(UUID id, UUID userId);
    Optional<BudgetEntity> findByUserIdAndCategoryIdAndBudgetMonth(UUID userId, UUID categoryId, String budgetMonth);
    long countByUserIdAndCategoryId(UUID userId, UUID categoryId);
}
