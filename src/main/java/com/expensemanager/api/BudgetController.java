package com.expensemanager.api;

import com.expensemanager.manager.BudgetManager;
import com.expensemanager.model.Budget;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {
    private final BudgetManager budgetManager;

    public BudgetController(BudgetManager budgetManager) {
        this.budgetManager = budgetManager;
    }

    @GetMapping
    public Map<String, Object> list(@RequestParam(required = false) String month) {
        YearMonth ym = (month != null && !month.isBlank()) ? YearMonth.parse(month.trim()) : YearMonth.now();
        List<Budget> budgets = budgetManager.getBudgetsForMonth(ym);

        BigDecimal totalBudget = BigDecimal.ZERO;
        BigDecimal totalSpent = BigDecimal.ZERO;
        List<Map<String, Object>> items = new ArrayList<>();

        for (Budget b : budgets) {
            BigDecimal limit = MoneyUtil.of(b.getLimitAmount());
            BigDecimal spent = MoneyUtil.of(budgetManager.getSpentAmount(b.getCategory(), ym));
            BigDecimal remaining = limit.subtract(spent);
            BigDecimal pct = MoneyUtil.pct(spent, limit);

            totalBudget = totalBudget.add(limit);
            totalSpent = totalSpent.add(spent);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("category", b.getCategory());
            m.put("month", b.getMonth().toString());
            m.put("limitAmount", limit);
            m.put("spent", spent);
            m.put("remaining", remaining);
            m.put("percentage", pct);
            m.put("status", budgetManager.getBudgetStatus(b).getLabel());
            items.add(m);
        }

        return Map.of(
                "month", ym.toString(),
                "totalBudget", totalBudget,
                "totalSpent", totalSpent,
                "remainingBudget", totalBudget.subtract(totalSpent),
                "items", items
        );
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createOrUpdate(@RequestBody Map<String, Object> body) {
        String category = String.valueOf(body.getOrDefault("category", "")).trim();
        YearMonth ym = body.get("month") != null
                ? YearMonth.parse(String.valueOf(body.get("month")).trim())
                : YearMonth.now();
        double limit = Double.parseDouble(String.valueOf(body.getOrDefault("limitAmount", "0")));
        budgetManager.setOrUpdateBudget(category, ym, limit);
        return ResponseEntity.status(HttpStatus.CREATED).body(list(ym.toString()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Budget existing = budgetManager.getAllBudgets().stream()
                .filter(b -> b.getId().equals(id))
                .findFirst()
                .orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        String category = String.valueOf(body.getOrDefault("category", existing.getCategory())).trim();
        YearMonth ym = body.get("month") != null
                ? YearMonth.parse(String.valueOf(body.get("month")).trim())
                : existing.getMonth();
        double limit = Double.parseDouble(String.valueOf(body.getOrDefault("limitAmount", existing.getLimitAmount())));
        budgetManager.updateBudget(id, category, ym, limit);
        return ResponseEntity.ok(list(ym.toString()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (budgetManager.deleteBudget(id)) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }
}
