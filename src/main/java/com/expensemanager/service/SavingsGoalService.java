package com.expensemanager.service;

import com.expensemanager.api.MoneyUtil;
import com.expensemanager.dto.DomainDtos.SavingsGoalRequest;
import com.expensemanager.entity.SavingsGoalEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.repository.SavingsGoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class SavingsGoalService {
    private final SavingsGoalRepository goalRepository;

    public SavingsGoalService(SavingsGoalRepository goalRepository) {
        this.goalRepository = goalRepository;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(UUID userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (SavingsGoalEntity g : goalRepository.findAllByUserIdOrderByCreatedAtDesc(userId)) {
            result.add(toDto(g));
        }
        return result;
    }

    @Transactional
    public Map<String, Object> create(UserEntity user, SavingsGoalRequest req) {
        SavingsGoalEntity goal = new SavingsGoalEntity();
        goal.setUser(user);
        goal.setName(req.name().trim());
        goal.setTargetAmount(req.targetAmount().setScale(2, RoundingMode.HALF_UP));
        goal.setCurrentAmount(req.currentAmount() != null
                ? req.currentAmount().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        goal.setTargetDate(req.targetDate());
        goal = goalRepository.save(goal);
        return toDto(goal);
    }

    @Transactional
    public List<Map<String, Object>> contribute(UUID userId, UUID id, BigDecimal amount) {
        SavingsGoalEntity goal = goalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found."));
        goal.setCurrentAmount(goal.getCurrentAmount().add(amount.setScale(2, RoundingMode.HALF_UP)));
        goalRepository.save(goal);
        return list(userId);
    }

    @Transactional
    public List<Map<String, Object>> update(UUID userId, UUID id, SavingsGoalRequest req) {
        SavingsGoalEntity goal = goalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found."));
        goal.setName(req.name().trim());
        goal.setTargetAmount(req.targetAmount().setScale(2, RoundingMode.HALF_UP));
        if (req.currentAmount() != null) {
            goal.setCurrentAmount(req.currentAmount().setScale(2, RoundingMode.HALF_UP));
        }
        goal.setTargetDate(req.targetDate());
        goalRepository.save(goal);
        return list(userId);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        SavingsGoalEntity goal = goalRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found."));
        goalRepository.delete(goal);
    }

    public static Map<String, Object> toDto(SavingsGoalEntity g) {
        BigDecimal target = g.getTargetAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal current = g.getCurrentAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal remaining = target.subtract(current).max(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", g.getId().toString());
        m.put("name", g.getName());
        m.put("targetAmount", target);
        m.put("currentAmount", current);
        m.put("remainingAmount", remaining);
        m.put("percentage", MoneyUtil.pct(current, target));
        m.put("targetDate", g.getTargetDate() != null ? g.getTargetDate().toString() : null);
        return m;
    }
}
