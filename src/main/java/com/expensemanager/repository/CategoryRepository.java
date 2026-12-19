package com.expensemanager.repository;

import com.expensemanager.entity.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<CategoryEntity, UUID> {
    List<CategoryEntity> findAllByUserIdOrderByDefaultCategoryDescNameAsc(UUID userId);
    Optional<CategoryEntity> findByIdAndUserId(UUID id, UUID userId);
    Optional<CategoryEntity> findByUserIdAndNameNormalized(UUID userId, String nameNormalized);
    boolean existsByUserIdAndNameNormalized(UUID userId, String nameNormalized);
    boolean existsByUserId(UUID userId);
}
