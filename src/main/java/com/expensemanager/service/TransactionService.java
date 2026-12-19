package com.expensemanager.service;

import com.expensemanager.api.MoneyUtil;
import com.expensemanager.dto.DomainDtos.TransactionRequest;
import com.expensemanager.entity.CategoryEntity;
import com.expensemanager.entity.TransactionEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.*;

@Service
public class TransactionService {
    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;

    public TransactionService(TransactionRepository transactionRepository, CategoryService categoryService) {
        this.transactionRepository = transactionRepository;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public List<TransactionEntity> getAll(UUID userId) {
        return transactionRepository.findAllByUserIdWithCategory(userId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> searchAndFilter(UUID userId, String query, String type,
                                               String category, LocalDate fromDate,
                                               LocalDate toDate, String sortBy) {
        TransactionType typeFilter = "Income".equalsIgnoreCase(type) ? TransactionType.INCOME
                : ("Expense".equalsIgnoreCase(type) ? TransactionType.EXPENSE : null);
        String q = (query == null) ? "" : query.trim().toLowerCase(Locale.ROOT);

        List<TransactionEntity> matched = new ArrayList<>();
        for (TransactionEntity t : transactionRepository.findAllByUserIdWithCategory(userId)) {
            if (typeFilter != null && t.getType() != typeFilter) continue;
            if (category != null && !category.equalsIgnoreCase("All")
                    && !t.getCategory().getName().equalsIgnoreCase(category)) continue;
            if (fromDate != null && t.getTxDate().isBefore(fromDate)) continue;
            if (toDate != null && t.getTxDate().isAfter(toDate)) continue;
            if (!q.isEmpty()) {
                boolean matches = t.getDescription().toLowerCase(Locale.ROOT).contains(q)
                        || t.getCategory().getName().toLowerCase(Locale.ROOT).contains(q)
                        || t.getTxDate().toString().contains(q)
                        || t.getType().getDisplayName().toLowerCase(Locale.ROOT).contains(q);
                if (!matches) continue;
            }
            matched.add(t);
        }

        if ("Date (Oldest)".equals(sortBy)) {
            matched.sort(Comparator.comparing(TransactionEntity::getTxDate)
                    .thenComparing(TransactionEntity::getCreatedAt));
        } else if ("Amount (High-Low)".equals(sortBy)) {
            matched.sort(Comparator.comparing(TransactionEntity::getAmount).reversed());
        } else if ("Amount (Low-High)".equals(sortBy)) {
            matched.sort(Comparator.comparing(TransactionEntity::getAmount));
        } else {
            matched.sort(Comparator.comparing(TransactionEntity::getTxDate).reversed()
                    .thenComparing(TransactionEntity::getCreatedAt).reversed());
        }

        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal filteredInc = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal filteredExp = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (TransactionEntity t : matched) {
            items.add(toDto(t));
            if (t.getType() == TransactionType.INCOME) {
                filteredInc = filteredInc.add(t.getAmount());
            } else {
                filteredExp = filteredExp.add(t.getAmount());
            }
        }

        return Map.of(
                "items", items,
                "count", items.size(),
                "filteredIncome", filteredInc,
                "filteredExpenses", filteredExp
        );
    }

    @Transactional
    public Map<String, Object> create(UserEntity user, TransactionRequest req) {
        TransactionType type = TransactionType.fromString(req.type());
        CategoryEntity category = categoryService.resolveOrCreate(user, req.category(), type.name());
        TransactionEntity entity = new TransactionEntity();
        entity.setUser(user);
        entity.setCategory(category);
        entity.setTxDate(req.date());
        entity.setType(type);
        entity.setPaymentMethod(req.paymentMethod() == null || req.paymentMethod().isBlank() ? "Cash" : req.paymentMethod().trim());
        entity.setAmount(req.amount().setScale(2, RoundingMode.HALF_UP));
        entity.setDescription(req.description().trim());
        entity = transactionRepository.save(entity);
        return toDto(entity);
    }

    @Transactional
    public Map<String, Object> update(UserEntity user, UUID id, TransactionRequest req) {
        TransactionEntity existing = transactionRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found."));

        TransactionType type = TransactionType.fromString(req.type());
        CategoryEntity category = categoryService.resolveOrCreate(user, req.category(), type.name());
        existing.setTxDate(req.date());
        existing.setType(type);
        existing.setCategory(category);
        existing.setPaymentMethod(req.paymentMethod() == null || req.paymentMethod().isBlank() ? "Cash" : req.paymentMethod().trim());
        existing.setAmount(req.amount().setScale(2, RoundingMode.HALF_UP));
        existing.setDescription(req.description().trim());
        existing = transactionRepository.save(existing);
        return toDto(existing);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        TransactionEntity existing = transactionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found."));
        transactionRepository.delete(existing);
    }

    public BigDecimal sumTotalIncome(List<TransactionEntity> all) {
        return all.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .map(TransactionEntity::getAmount)
                .reduce(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), BigDecimal::add);
    }

    public BigDecimal sumTotalExpenses(List<TransactionEntity> all) {
        return all.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .map(TransactionEntity::getAmount)
                .reduce(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), BigDecimal::add);
    }

    public BigDecimal sumExpensesForMonth(List<TransactionEntity> all, YearMonth ym) {
        return all.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE && YearMonth.from(t.getTxDate()).equals(ym))
                .map(TransactionEntity::getAmount)
                .reduce(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), BigDecimal::add);
    }

    public Map<String, BigDecimal> expenseByCategory(List<TransactionEntity> all) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (TransactionEntity t : all) {
            if (t.getType() == TransactionType.EXPENSE) {
                map.merge(t.getCategory().getName(), t.getAmount(), BigDecimal::add);
            }
        }
        return map;
    }

    public Map<YearMonth, BigDecimal[]> monthlyIncomeAndExpenses(List<TransactionEntity> all, int maxMonths) {
        TreeMap<YearMonth, BigDecimal[]> map = new TreeMap<>();
        for (TransactionEntity t : all) {
            YearMonth ym = YearMonth.from(t.getTxDate());
            BigDecimal[] pair = map.computeIfAbsent(ym, k -> new BigDecimal[]{
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            });
            if (t.getType() == TransactionType.INCOME) {
                pair[0] = pair[0].add(t.getAmount());
            } else {
                pair[1] = pair[1].add(t.getAmount());
            }
        }
        while (map.size() > maxMonths) {
            map.pollFirstEntry();
        }
        return map;
    }

    public Map<LocalDate, BigDecimal> dailyExpenseSummary(List<TransactionEntity> all) {
        TreeMap<LocalDate, BigDecimal> map = new TreeMap<>(Comparator.reverseOrder());
        for (TransactionEntity t : all) {
            if (t.getType() == TransactionType.EXPENSE) {
                map.merge(t.getTxDate(), t.getAmount(), BigDecimal::add);
            }
        }
        return map;
    }

    public Map<String, BigDecimal> weeklyExpenseSummary(List<TransactionEntity> all) {
        TreeMap<String, BigDecimal> map = new TreeMap<>(Comparator.reverseOrder());
        WeekFields wf = WeekFields.ISO;
        for (TransactionEntity t : all) {
            if (t.getType() == TransactionType.EXPENSE) {
                int year = t.getTxDate().get(wf.weekBasedYear());
                int week = t.getTxDate().get(wf.weekOfWeekBasedYear());
                String key = String.format("%d-W%02d", year, week);
                map.merge(key, t.getAmount(), BigDecimal::add);
            }
        }
        return map;
    }

    public Map<YearMonth, BigDecimal> monthlyExpenseSummary(List<TransactionEntity> all) {
        TreeMap<YearMonth, BigDecimal> map = new TreeMap<>(Comparator.reverseOrder());
        for (TransactionEntity t : all) {
            if (t.getType() == TransactionType.EXPENSE) {
                map.merge(YearMonth.from(t.getTxDate()), t.getAmount(), BigDecimal::add);
            }
        }
        return map;
    }

    public static Map<String, Object> toDto(TransactionEntity t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId().toString());
        m.put("date", t.getTxDate().toString());
        m.put("type", t.getType().name());
        m.put("typeLabel", t.getType().getDisplayName());
        m.put("category", t.getCategory().getName());
        m.put("categoryId", t.getCategory().getId().toString());
        m.put("paymentMethod", t.getPaymentMethod());
        m.put("amount", MoneyUtil.of(t.getAmount().doubleValue()));
        m.put("description", t.getDescription());
        return m;
    }
}
