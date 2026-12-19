package com.expensemanager.service;

import com.expensemanager.dto.DomainDtos.BillReminderRequest;
import com.expensemanager.entity.BillReminderEntity;
import com.expensemanager.entity.CategoryEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.repository.BillReminderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class BillReminderService {
    private final BillReminderRepository billRepository;
    private final CategoryService categoryService;

    public BillReminderService(BillReminderRepository billRepository, CategoryService categoryService) {
        this.billRepository = billRepository;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(UUID userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (BillReminderEntity b : billRepository.findAllByUserIdWithCategory(userId)) {
            result.add(toDto(b));
        }
        return result;
    }

    @Transactional
    public List<Map<String, Object>> create(UserEntity user, BillReminderRequest req) {
        CategoryEntity category = categoryService.resolveOrCreate(user, req.category(), "EXPENSE");
        BillReminderEntity bill = new BillReminderEntity();
        bill.setUser(user);
        bill.setCategory(category);
        bill.setTitle(req.title().trim());
        bill.setAmount(req.amount().setScale(2, RoundingMode.HALF_UP));
        bill.setDueDate(req.dueDate());
        bill.setReminderDate(req.reminderDate() != null ? req.reminderDate() : req.dueDate().minusDays(2));
        bill.setPaid(false);
        billRepository.save(bill);
        return list(user.getId());
    }

    @Transactional
    public List<Map<String, Object>> markPaid(UUID userId, UUID id) {
        BillReminderEntity bill = billRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill reminder not found."));
        bill.setPaid(true);
        bill.setPaidDate(LocalDate.now());
        billRepository.save(bill);
        return list(userId);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        BillReminderEntity bill = billRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill reminder not found."));
        billRepository.delete(bill);
    }

    public static Map<String, Object> toDto(BillReminderEntity b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId().toString());
        m.put("title", b.getTitle());
        m.put("category", b.getCategory().getName());
        m.put("amount", b.getAmount().setScale(2, RoundingMode.HALF_UP));
        m.put("dueDate", b.getDueDate().toString());
        m.put("reminderDate", b.getReminderDate().toString());
        m.put("paid", b.isPaid());
        m.put("overdue", b.isOverdue());
        m.put("paidDate", b.getPaidDate() != null ? b.getPaidDate().toString() : null);
        return m;
    }
}
