package com.expensemanager.service;

import com.expensemanager.entity.*;
import com.expensemanager.model.RecurringTransaction.Frequency;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class BackupMigrationService {
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final SavingsGoalRepository goalRepository;
    private final RecurringTransactionRepository recurringRepository;
    private final BillReminderRepository billRepository;
    private final UserSettingsRepository settingsRepository;
    private final CategoryService categoryService;
    private final SettingsService settingsService;

    public BackupMigrationService(CategoryRepository categoryRepository,
                                  TransactionRepository transactionRepository,
                                  BudgetRepository budgetRepository,
                                  SavingsGoalRepository goalRepository,
                                  RecurringTransactionRepository recurringRepository,
                                  BillReminderRepository billRepository,
                                  UserSettingsRepository settingsRepository,
                                  CategoryService categoryService,
                                  SettingsService settingsService) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
        this.goalRepository = goalRepository;
        this.recurringRepository = recurringRepository;
        this.billRepository = billRepository;
        this.settingsRepository = settingsRepository;
        this.categoryService = categoryService;
        this.settingsService = settingsService;
    }

    @Transactional
    public Map<String, Object> exportUserBundle(UserEntity user) {
        UUID userId = user.getId();
        UserSettingsEntity settings = settingsService.getOrCreate(user);

        List<Map<String, Object>> categories = categoryRepository.findAllByUserIdOrderByDefaultCategoryDescNameAsc(userId)
                .stream().map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId().toString());
                    m.put("name", c.getName());
                    m.put("type", c.getType());
                    m.put("colorHex", c.getColorHex());
                    m.put("defaultCategory", c.isDefaultCategory());
                    return m;
                }).toList();

        List<Map<String, Object>> transactions = transactionRepository.findAllByUserIdWithCategory(userId)
                .stream().map(t -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", t.getId().toString());
                    m.put("date", t.getTxDate().toString());
                    m.put("type", t.getType().name());
                    m.put("category", t.getCategory().getName());
                    m.put("paymentMethod", t.getPaymentMethod());
                    m.put("amount", t.getAmount());
                    m.put("description", t.getDescription());
                    m.put("createdAt", t.getCreatedAt().toString());
                    return m;
                }).toList();

        List<Map<String, Object>> budgets = budgetRepository.findAllByUserIdWithCategory(userId)
                .stream().map(b -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", b.getId().toString());
                    m.put("category", b.getCategory().getName());
                    m.put("month", b.getBudgetMonth());
                    m.put("limitAmount", b.getLimitAmount());
                    m.put("createdAt", b.getCreatedAt().toString());
                    return m;
                }).toList();

        List<Map<String, Object>> goals = goalRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
                .stream().map(g -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", g.getId().toString());
                    m.put("name", g.getName());
                    m.put("targetAmount", g.getTargetAmount());
                    m.put("currentAmount", g.getCurrentAmount());
                    m.put("targetDate", g.getTargetDate() != null ? g.getTargetDate().toString() : null);
                    m.put("createdAt", g.getCreatedAt().toString());
                    return m;
                }).toList();

        List<Map<String, Object>> recurring = recurringRepository.findAllByUserIdWithCategory(userId)
                .stream().map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId().toString());
                    m.put("type", r.getType().name());
                    m.put("category", r.getCategory().getName());
                    m.put("paymentMethod", r.getPaymentMethod());
                    m.put("amount", r.getAmount());
                    m.put("description", r.getDescription());
                    m.put("frequency", r.getFrequency().name());
                    m.put("startDate", r.getStartDate().toString());
                    m.put("endDate", r.getEndDate() != null ? r.getEndDate().toString() : null);
                    m.put("active", r.isActive());
                    m.put("lastGeneratedDate", r.getLastGeneratedDate() != null ? r.getLastGeneratedDate().toString() : null);
                    m.put("createdAt", r.getCreatedAt().toString());
                    return m;
                }).toList();

        List<Map<String, Object>> bills = billRepository.findAllByUserIdWithCategory(userId)
                .stream().map(b -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", b.getId().toString());
                    m.put("title", b.getTitle());
                    m.put("category", b.getCategory().getName());
                    m.put("amount", b.getAmount());
                    m.put("dueDate", b.getDueDate().toString());
                    m.put("reminderDate", b.getReminderDate().toString());
                    m.put("paid", b.isPaid());
                    m.put("paidDate", b.getPaidDate() != null ? b.getPaidDate().toString() : null);
                    m.put("createdAt", b.getCreatedAt().toString());
                    return m;
                }).toList();

        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("exportedAt", Instant.now().toString());
        bundle.put("settings", SettingsService.toDto(settings));
        bundle.put("categories", categories);
        bundle.put("transactions", transactions);
        bundle.put("budgets", budgets);
        bundle.put("savingsGoals", goals);
        bundle.put("recurringTransactions", recurring);
        bundle.put("billReminders", bills);
        return bundle;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Integer> importUserBundle(UserEntity user, Map<String, Object> bundle) {
        UUID userId = user.getId();
        int importedCategories = 0;
        int importedTransactions = 0;
        int importedBudgets = 0;
        int importedGoals = 0;
        int importedRecurring = 0;
        int importedBills = 0;

        if (bundle.get("settings") instanceof Map<?, ?> rawSettings) {
            UserSettingsEntity s = settingsService.getOrCreate(user);
            s.setCurrencyCode(str(rawSettings.get("currencyCode"), s.getCurrencyCode()));
            s.setCurrencySymbol(str(rawSettings.get("currencySymbol"), s.getCurrencySymbol()));
            s.setTheme(str(rawSettings.get("theme"), s.getTheme()));
            s.setDateFormat(str(rawSettings.get("dateFormat"), s.getDateFormat()));
            s.setDisplayName(str(rawSettings.get("userName"), s.getDisplayName()));
            settingsRepository.save(s);
        }

        if (bundle.get("categories") instanceof List<?> rawCats) {
            for (Object item : rawCats) {
                if (!(item instanceof Map<?, ?> row)) continue;
                String name = str(row.get("name"), null);
                if (name == null || name.isBlank()) continue;
                String norm = name.trim().toLowerCase(Locale.ROOT);
                if (categoryRepository.existsByUserIdAndNameNormalized(userId, norm)) continue;

                UUID rawId = parseUuidOrNew(row.get("id"));
                UUID id = categoryRepository.existsById(rawId) ? scopedUuid(userId, rawId) : rawId;
                if (categoryRepository.findByIdAndUserId(id, userId).isPresent()) continue;

                CategoryEntity c = new CategoryEntity();
                c.setId(id);
                c.setUser(user);
                c.setName(name.trim());
                c.setType(str(row.get("type"), "EXPENSE").toUpperCase(Locale.ROOT));
                c.setColorHex(str(row.get("colorHex"), "#64748B"));
                c.setDefaultCategory(Boolean.parseBoolean(String.valueOf(row.get("defaultCategory"))));
                categoryRepository.save(c);
                importedCategories++;
            }
        }

        if (bundle.get("transactions") instanceof List<?> rawTxs) {
            for (Object item : rawTxs) {
                if (!(item instanceof Map<?, ?> row)) continue;
                UUID rawId = parseUuidOrNew(row.get("id"));
                if (transactionRepository.findByIdAndUserId(rawId, userId).isPresent()) continue;
                UUID id = transactionRepository.existsById(rawId) ? scopedUuid(userId, rawId) : rawId;
                if (transactionRepository.findByIdAndUserId(id, userId).isPresent()) continue;

                TransactionType type = TransactionType.fromString(str(row.get("type"), "EXPENSE"));
                CategoryEntity cat = categoryService.resolveOrCreate(user, str(row.get("category"), "Others"), type.name());

                TransactionEntity t = new TransactionEntity();
                t.setId(id);
                t.setUser(user);
                t.setCategory(cat);
                t.setTxDate(LocalDate.parse(str(row.get("date"), LocalDate.now().toString())));
                t.setType(type);
                t.setPaymentMethod(str(row.get("paymentMethod"), "Cash"));
                t.setAmount(decimal(row.get("amount")));
                t.setDescription(str(row.get("description"), "Imported transaction"));
                t.setCreatedAt(parseInstant(row.get("createdAt")));
                transactionRepository.save(t);
                importedTransactions++;
            }
        }

        if (bundle.get("budgets") instanceof List<?> rawBudgets) {
            for (Object item : rawBudgets) {
                if (!(item instanceof Map<?, ?> row)) continue;
                String month = str(row.get("month"), null);
                if (month == null) continue;
                CategoryEntity cat = categoryService.resolveOrCreate(user, str(row.get("category"), "Others"), "EXPENSE");
                if (budgetRepository.findByUserIdAndCategoryIdAndBudgetMonth(userId, cat.getId(), month).isPresent()) {
                    continue;
                }
                UUID rawId = parseUuidOrNew(row.get("id"));
                UUID id = budgetRepository.existsById(rawId) ? scopedUuid(userId, rawId) : rawId;
                BudgetEntity b = new BudgetEntity();
                b.setId(id);
                b.setUser(user);
                b.setCategory(cat);
                b.setBudgetMonth(month);
                b.setLimitAmount(decimal(row.get("limitAmount")));
                b.setCreatedAt(parseInstant(row.get("createdAt")));
                budgetRepository.save(b);
                importedBudgets++;
            }
        }

        if (bundle.get("savingsGoals") instanceof List<?> rawGoals) {
            for (Object item : rawGoals) {
                if (!(item instanceof Map<?, ?> row)) continue;
                UUID rawId = parseUuidOrNew(row.get("id"));
                if (goalRepository.findByIdAndUserId(rawId, userId).isPresent()) continue;
                UUID id = goalRepository.existsById(rawId) ? scopedUuid(userId, rawId) : rawId;
                if (goalRepository.findByIdAndUserId(id, userId).isPresent()) continue;

                SavingsGoalEntity g = new SavingsGoalEntity();
                g.setId(id);
                g.setUser(user);
                g.setName(str(row.get("name"), "Savings Goal"));
                g.setTargetAmount(decimal(row.get("targetAmount")));
                g.setCurrentAmount(decimalOrZero(row.get("currentAmount")));
                g.setTargetDate(parseLocalDateNullable(row.get("targetDate")));
                g.setCreatedAt(parseInstant(row.get("createdAt")));
                goalRepository.save(g);
                importedGoals++;
            }
        }

        if (bundle.get("recurringTransactions") instanceof List<?> rawRecs) {
            for (Object item : rawRecs) {
                if (!(item instanceof Map<?, ?> row)) continue;
                UUID rawId = parseUuidOrNew(row.get("id"));
                if (recurringRepository.findByIdAndUserId(rawId, userId).isPresent()) continue;
                UUID id = recurringRepository.existsById(rawId) ? scopedUuid(userId, rawId) : rawId;
                if (recurringRepository.findByIdAndUserId(id, userId).isPresent()) continue;

                TransactionType type = TransactionType.fromString(str(row.get("type"), "EXPENSE"));
                CategoryEntity cat = categoryService.resolveOrCreate(user, str(row.get("category"), "Others"), type.name());

                RecurringTransactionEntity r = new RecurringTransactionEntity();
                r.setId(id);
                r.setUser(user);
                r.setCategory(cat);
                r.setType(type);
                r.setPaymentMethod(str(row.get("paymentMethod"), "Bank Transfer"));
                r.setAmount(decimal(row.get("amount")));
                r.setDescription(str(row.get("description"), "Recurring"));
                r.setFrequency(Frequency.fromString(str(row.get("frequency"), "MONTHLY")));
                r.setStartDate(LocalDate.parse(str(row.get("startDate"), LocalDate.now().toString())));
                r.setEndDate(parseLocalDateNullable(row.get("endDate")));
                r.setActive(Boolean.parseBoolean(String.valueOf(row.get("active"))));
                r.setLastGeneratedDate(parseLocalDateNullable(row.get("lastGeneratedDate")));
                r.setCreatedAt(parseInstant(row.get("createdAt")));
                recurringRepository.save(r);
                importedRecurring++;
            }
        }

        if (bundle.get("billReminders") instanceof List<?> rawBills) {
            for (Object item : rawBills) {
                if (!(item instanceof Map<?, ?> row)) continue;
                UUID rawId = parseUuidOrNew(row.get("id"));
                if (billRepository.findByIdAndUserId(rawId, userId).isPresent()) continue;
                UUID id = billRepository.existsById(rawId) ? scopedUuid(userId, rawId) : rawId;
                if (billRepository.findByIdAndUserId(id, userId).isPresent()) continue;

                CategoryEntity cat = categoryService.resolveOrCreate(user, str(row.get("category"), "Bills"), "EXPENSE");
                LocalDate due = LocalDate.parse(str(row.get("dueDate"), LocalDate.now().toString()));
                LocalDate rem = parseLocalDateNullable(row.get("reminderDate"));

                BillReminderEntity b = new BillReminderEntity();
                b.setId(id);
                b.setUser(user);
                b.setCategory(cat);
                b.setTitle(str(row.get("title"), "Bill"));
                b.setAmount(decimal(row.get("amount")));
                b.setDueDate(due);
                b.setReminderDate(rem != null ? rem : due.minusDays(2));
                b.setPaid(Boolean.parseBoolean(String.valueOf(row.get("paid"))));
                b.setPaidDate(parseLocalDateNullable(row.get("paidDate")));
                b.setCreatedAt(parseInstant(row.get("createdAt")));
                billRepository.save(b);
                importedBills++;
            }
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("categories", importedCategories);
        counts.put("transactions", importedTransactions);
        counts.put("budgets", importedBudgets);
        counts.put("savingsGoals", importedGoals);
        counts.put("recurringTransactions", importedRecurring);
        counts.put("billReminders", importedBills);
        return counts;
    }

    private static String str(Object val, String fallback) {
        if (val == null) return fallback;
        String s = String.valueOf(val).trim();
        return (s.isEmpty() || "null".equalsIgnoreCase(s)) ? fallback : s;
    }

    private static BigDecimal decimal(Object val) {
        BigDecimal d = decimalOrZero(val);
        if (d.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Imported amount must be greater than zero.");
        }
        return d;
    }

    private static BigDecimal decimalOrZero(Object val) {
        if (val == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return new BigDecimal(String.valueOf(val).trim()).setScale(2, RoundingMode.HALF_UP);
    }

    private static UUID parseUuidOrNew(Object val) {
        if (val == null) return UUID.randomUUID();
        try {
            return UUID.fromString(String.valueOf(val).trim());
        } catch (Exception e) {
            return UUID.randomUUID();
        }
    }

    private static UUID scopedUuid(UUID userId, UUID sourceId) {
        return UUID.nameUUIDFromBytes((userId.toString() + ":" + sourceId.toString())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static LocalDate parseLocalDateNullable(Object val) {
        String s = str(val, null);
        return s == null ? null : LocalDate.parse(s);
    }

    private static Instant parseInstant(Object val) {
        String s = str(val, null);
        if (s == null) return Instant.now();
        try {
            return Instant.parse(s);
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(s).toInstant(ZoneOffset.UTC);
            } catch (Exception ignored) {
                return Instant.now();
            }
        }
    }
}
