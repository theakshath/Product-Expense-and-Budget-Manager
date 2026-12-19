package com.expensemanager.service;

import com.expensemanager.dto.DomainDtos.CategoryRequest;
import com.expensemanager.entity.CategoryEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.exception.ConflictException;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.repository.BudgetRepository;
import com.expensemanager.repository.CategoryRepository;
import com.expensemanager.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class CategoryService {
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;

    public CategoryService(CategoryRepository categoryRepository,
                           TransactionRepository transactionRepository,
                           BudgetRepository budgetRepository) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(UUID userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (CategoryEntity c : categoryRepository.findAllByUserIdOrderByDefaultCategoryDescNameAsc(userId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId().toString());
            m.put("name", c.getName());
            m.put("type", c.getType());
            m.put("colorHex", c.getColorHex());
            m.put("defaultCategory", c.isDefaultCategory());
            m.put("transactionCount", transactionRepository.countByUserIdAndCategoryId(userId, c.getId()));
            m.put("budgetCount", budgetRepository.countByUserIdAndCategoryId(userId, c.getId()));
            result.add(m);
        }
        return result;
    }

    @Transactional
    public List<Map<String, Object>> create(UserEntity user, CategoryRequest req) {
        String norm = req.name().trim().toLowerCase(Locale.ROOT);
        if (categoryRepository.existsByUserIdAndNameNormalized(user.getId(), norm)) {
            throw new ConflictException("Category '" + req.name().trim() + "' already exists.");
        }
        CategoryEntity entity = new CategoryEntity();
        entity.setUser(user);
        entity.setName(req.name().trim());
        entity.setType(normalizeType(req.type()));
        entity.setColorHex(req.colorHex() != null && !req.colorHex().isBlank() ? req.colorHex().trim() : "#20A477");
        entity.setDefaultCategory(false);
        categoryRepository.save(entity);
        return list(user.getId());
    }

    @Transactional
    public List<Map<String, Object>> update(UUID userId, UUID id, CategoryRequest req) {
        CategoryEntity existing = categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));

        String newNorm = req.name().trim().toLowerCase(Locale.ROOT);
        categoryRepository.findByUserIdAndNameNormalized(userId, newNorm)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Another category with that name already exists.");
                });

        existing.setName(req.name().trim());
        existing.setType(normalizeType(req.type()));
        if (req.colorHex() != null && !req.colorHex().isBlank()) {
            existing.setColorHex(req.colorHex().trim());
        }
        categoryRepository.save(existing);
        return list(userId);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        CategoryEntity existing = categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));

        long txCount = transactionRepository.countByUserIdAndCategoryId(userId, id);
        long bCount = budgetRepository.countByUserIdAndCategoryId(userId, id);
        if (txCount > 0 || bCount > 0) {
            throw new ConflictException("Cannot delete '" + existing.getName() + "' while used by "
                    + txCount + " transaction(s) and " + bCount + " budget(s).");
        }
        categoryRepository.delete(existing);
    }

    @Transactional
    public CategoryEntity resolveOrCreate(UserEntity user, String categoryName, String fallbackType) {
        String clean = (categoryName == null || categoryName.isBlank()) ? "Others" : categoryName.trim();
        String norm = clean.toLowerCase(Locale.ROOT);
        return categoryRepository.findByUserIdAndNameNormalized(user.getId(), norm)
                .orElseGet(() -> {
                    CategoryEntity c = new CategoryEntity();
                    c.setUser(user);
                    c.setName(clean);
                    c.setType(normalizeType(fallbackType));
                    c.setColorHex("#64748B");
                    c.setDefaultCategory(false);
                    return categoryRepository.save(c);
                });
    }

    private String normalizeType(String raw) {
        if (raw == null || raw.isBlank()) return "EXPENSE";
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (!upper.equals("EXPENSE") && !upper.equals("INCOME") && !upper.equals("BOTH")) {
            throw new IllegalArgumentException("Category type must be EXPENSE, INCOME, or BOTH.");
        }
        return upper;
    }
}
