package com.expensemanager.api;

import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {
    private final TransactionManager transactionManager;

    public TransactionController(TransactionManager transactionManager) {
        this.transactionManager = transactionManager;
    }

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "All") String type,
            @RequestParam(required = false, defaultValue = "All") String category,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false, defaultValue = "Date (Newest)") String sort) {

        TransactionType typeFilter = "Income".equalsIgnoreCase(type) ? TransactionType.INCOME
                : ("Expense".equalsIgnoreCase(type) ? TransactionType.EXPENSE : null);
        LocalDate fromDate = (from != null && !from.isBlank()) ? LocalDate.parse(from.trim()) : null;
        LocalDate toDate = (to != null && !to.isBlank()) ? LocalDate.parse(to.trim()) : null;

        List<Transaction> matched = transactionManager.searchAndFilter(query, typeFilter, category, fromDate, toDate, sort);
        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal filteredInc = BigDecimal.ZERO;
        BigDecimal filteredExp = BigDecimal.ZERO;

        for (Transaction t : matched) {
            items.add(toDto(t));
            BigDecimal amt = MoneyUtil.of(t.getAmount());
            if (t.getType() == TransactionType.INCOME) {
                filteredInc = filteredInc.add(amt);
            } else {
                filteredExp = filteredExp.add(amt);
            }
        }

        return Map.of(
                "items", items,
                "count", items.size(),
                "filteredIncome", filteredInc,
                "filteredExpenses", filteredExp
        );
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        LocalDate date = LocalDate.parse(String.valueOf(body.getOrDefault("date", LocalDate.now().toString())).trim());
        TransactionType type = TransactionType.fromString(String.valueOf(body.getOrDefault("type", "EXPENSE")));
        String category = String.valueOf(body.getOrDefault("category", "Others")).trim();
        String paymentMethod = String.valueOf(body.getOrDefault("paymentMethod", "Cash")).trim();
        double amount = parsePositiveAmount(body.get("amount"));
        String description = String.valueOf(body.getOrDefault("description", "")).trim();
        if (description.isEmpty()) {
            throw new IllegalArgumentException("Description cannot be empty.");
        }

        Transaction tx = new Transaction(date, type, category, paymentMethod, amount, description);
        transactionManager.addTransaction(tx);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(tx));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Transaction existing = transactionManager.getAllTransactions().stream()
                .filter(t -> t.getId().equals(id))
                .findFirst()
                .orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }

        LocalDate date = LocalDate.parse(String.valueOf(body.getOrDefault("date", existing.getDate().toString())).trim());
        TransactionType type = TransactionType.fromString(String.valueOf(body.getOrDefault("type", existing.getType().name())));
        String category = String.valueOf(body.getOrDefault("category", existing.getCategory())).trim();
        String paymentMethod = String.valueOf(body.getOrDefault("paymentMethod", existing.getPaymentMethod())).trim();
        double amount = parsePositiveAmount(body.get("amount"));
        String description = String.valueOf(body.getOrDefault("description", existing.getDescription())).trim();
        if (description.isEmpty()) {
            throw new IllegalArgumentException("Description cannot be empty.");
        }

        Transaction updated = new Transaction(id, date, type, category, paymentMethod, amount, description, existing.getCreatedAt());
        transactionManager.updateTransaction(updated);
        return ResponseEntity.ok(toDto(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (transactionManager.deleteTransaction(id)) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }

    private double parsePositiveAmount(Object raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Amount is required.");
        }
        double val;
        try {
            val = Double.parseDouble(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Amount must be a valid number.");
        }
        if (val <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        return val;
    }

    public static Map<String, Object> toDto(Transaction t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("date", t.getDate().toString());
        m.put("type", t.getType().name());
        m.put("typeLabel", t.getType().getDisplayName());
        m.put("category", t.getCategory());
        m.put("paymentMethod", t.getPaymentMethod());
        m.put("amount", MoneyUtil.of(t.getAmount()));
        m.put("description", t.getDescription());
        return m;
    }
}
