package com.expensemanager.api;

import com.expensemanager.entity.TransactionEntity;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.TransactionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@RestController
@RequestMapping("/api/calendar")
public class CalendarController {
    private final TransactionService transactionService;
    private final CurrentUserService currentUserService;

    public CalendarController(TransactionService transactionService, CurrentUserService currentUserService) {
        this.transactionService = transactionService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> getMonth(@RequestParam(required = false) String month) {
        YearMonth ym = (month != null && !month.isBlank()) ? YearMonth.parse(month.trim()) : YearMonth.now();
        UUID userId = currentUserService.requireUserId();

        Map<String, List<Map<String, Object>>> byDay = new LinkedHashMap<>();
        Map<String, BigDecimal> dailyIncome = new LinkedHashMap<>();
        Map<String, BigDecimal> dailyExpense = new LinkedHashMap<>();

        for (TransactionEntity t : transactionService.getAll(userId)) {
            if (YearMonth.from(t.getTxDate()).equals(ym)) {
                String key = t.getTxDate().toString();
                byDay.computeIfAbsent(key, k -> new ArrayList<>()).add(TransactionService.toDto(t));
                BigDecimal amt = t.getAmount().setScale(2, RoundingMode.HALF_UP);
                if (t.getType() == TransactionType.INCOME) {
                    dailyIncome.merge(key, amt, BigDecimal::add);
                } else {
                    dailyExpense.merge(key, amt, BigDecimal::add);
                }
            }
        }

        List<Map<String, Object>> days = new ArrayList<>();
        for (int d = 1; d <= ym.lengthOfMonth(); d++) {
            LocalDate date = ym.atDay(d);
            String key = date.toString();
            days.add(Map.of(
                    "date", key,
                    "day", d,
                    "income", dailyIncome.getOrDefault(key, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)),
                    "expense", dailyExpense.getOrDefault(key, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)),
                    "transactions", byDay.getOrDefault(key, List.of())
            ));
        }

        return Map.of(
                "month", ym.toString(),
                "firstDayOfWeek", ym.atDay(1).getDayOfWeek().getValue(),
                "days", days
        );
    }
}
