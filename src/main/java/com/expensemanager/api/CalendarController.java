package com.expensemanager.api;

import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@RestController
@RequestMapping("/api/calendar")
public class CalendarController {
    private final TransactionManager transactionManager;

    public CalendarController(TransactionManager transactionManager) {
        this.transactionManager = transactionManager;
    }

    @GetMapping
    public Map<String, Object> getMonth(@RequestParam(required = false) String month) {
        YearMonth ym = (month != null && !month.isBlank()) ? YearMonth.parse(month.trim()) : YearMonth.now();
        Map<String, List<Map<String, Object>>> byDay = new LinkedHashMap<>();
        Map<String, BigDecimal> dailyIncome = new LinkedHashMap<>();
        Map<String, BigDecimal> dailyExpense = new LinkedHashMap<>();

        for (Transaction t : transactionManager.getAllTransactions()) {
            if (YearMonth.from(t.getDate()).equals(ym)) {
                String key = t.getDate().toString();
                byDay.computeIfAbsent(key, k -> new ArrayList<>()).add(TransactionController.toDto(t));
                BigDecimal amt = MoneyUtil.of(t.getAmount());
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
                    "income", dailyIncome.getOrDefault(key, BigDecimal.ZERO.setScale(2)),
                    "expense", dailyExpense.getOrDefault(key, BigDecimal.ZERO.setScale(2)),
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
