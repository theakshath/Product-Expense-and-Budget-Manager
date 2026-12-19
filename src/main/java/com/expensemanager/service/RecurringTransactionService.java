package com.expensemanager.service;

import com.expensemanager.dto.DomainDtos.RecurringRequest;
import com.expensemanager.entity.CategoryEntity;
import com.expensemanager.entity.RecurringTransactionEntity;
import com.expensemanager.entity.TransactionEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.model.RecurringTransaction.Frequency;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.repository.RecurringTransactionRepository;
import com.expensemanager.repository.TransactionRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class RecurringTransactionService {
    private final RecurringTransactionRepository recurringRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;

    public RecurringTransactionService(RecurringTransactionRepository recurringRepository,
                                       TransactionRepository transactionRepository,
                                       CategoryService categoryService) {
        this.recurringRepository = recurringRepository;
        this.transactionRepository = transactionRepository;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(UUID userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (RecurringTransactionEntity r : recurringRepository.findAllByUserIdWithCategory(userId)) {
            result.add(toDto(r));
        }
        return result;
    }

    @Transactional
    public List<Map<String, Object>> create(UserEntity user, RecurringRequest req) {
        TransactionType type = TransactionType.fromString(req.type());
        CategoryEntity category = categoryService.resolveOrCreate(user, req.category(), type.name());

        RecurringTransactionEntity entity = new RecurringTransactionEntity();
        entity.setUser(user);
        entity.setCategory(category);
        entity.setType(type);
        entity.setPaymentMethod(req.paymentMethod() == null || req.paymentMethod().isBlank()
                ? "Bank Transfer" : req.paymentMethod().trim());
        entity.setAmount(req.amount().setScale(2, RoundingMode.HALF_UP));
        entity.setDescription(req.description().trim());
        entity.setFrequency(Frequency.fromString(req.frequency()));
        entity.setStartDate(req.startDate());
        entity.setEndDate(req.endDate());
        entity.setActive(true);
        recurringRepository.save(entity);

        processDueForUser(user.getId());
        return list(user.getId());
    }

    @Transactional
    public List<Map<String, Object>> toggle(UUID userId, UUID id) {
        RecurringTransactionEntity r = recurringRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring transaction not found."));
        r.setActive(!r.isActive());
        recurringRepository.save(r);
        return list(userId);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        RecurringTransactionEntity r = recurringRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring transaction not found."));
        recurringRepository.delete(r);
    }

    @Transactional
    public int processDueForUser(UUID userId) {
        List<RecurringTransactionEntity> items = recurringRepository.findAllByUserIdWithCategory(userId);
        return processItems(items);
    }

    @Scheduled(cron = "0 5 0 * * *")
    @Transactional
    public void processDueForAllUsers() {
        processItems(recurringRepository.findAllActiveWithCategoryAndUser());
    }

    private int processItems(List<RecurringTransactionEntity> items) {
        LocalDate today = LocalDate.now();
        int generatedCount = 0;

        for (RecurringTransactionEntity r : items) {
            if (!r.isActive()) continue;
            boolean changed = false;
            LocalDate nextDue = r.getNextDueDate();
            while (!nextDue.isAfter(today)) {
                if (r.getEndDate() != null && nextDue.isAfter(r.getEndDate())) {
                    r.setActive(false);
                    changed = true;
                    break;
                }
                String expectedDesc = r.getDescription() + " [Recurring]";
                boolean exists = transactionRepository
                        .existsByUserIdAndTxDateAndTypeAndCategoryIdAndAmountAndDescriptionIgnoreCase(
                                r.getUser().getId(), nextDue, r.getType(),
                                r.getCategory().getId(), r.getAmount(), expectedDesc);
                if (!exists) {
                    TransactionEntity tx = new TransactionEntity();
                    tx.setUser(r.getUser());
                    tx.setCategory(r.getCategory());
                    tx.setTxDate(nextDue);
                    tx.setType(r.getType());
                    tx.setPaymentMethod(r.getPaymentMethod());
                    tx.setAmount(r.getAmount());
                    tx.setDescription(expectedDesc);
                    transactionRepository.save(tx);
                    generatedCount++;
                }
                r.setLastGeneratedDate(nextDue);
                changed = true;
                nextDue = r.getNextDueDate();
            }
            if (changed) {
                recurringRepository.save(r);
            }
        }
        return generatedCount;
    }

    public static Map<String, Object> toDto(RecurringTransactionEntity r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId().toString());
        m.put("type", r.getType().name());
        m.put("typeLabel", r.getType().getDisplayName());
        m.put("category", r.getCategory().getName());
        m.put("paymentMethod", r.getPaymentMethod());
        m.put("amount", r.getAmount().setScale(2, RoundingMode.HALF_UP));
        m.put("description", r.getDescription());
        m.put("frequency", r.getFrequency().name());
        m.put("frequencyLabel", r.getFrequency().getDisplayName());
        m.put("startDate", r.getStartDate().toString());
        m.put("endDate", r.getEndDate() != null ? r.getEndDate().toString() : null);
        m.put("lastGeneratedDate", r.getLastGeneratedDate() != null ? r.getLastGeneratedDate().toString() : null);
        m.put("active", r.isActive());
        return m;
    }
}
