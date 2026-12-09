package com.expensemanager.api;

import com.expensemanager.manager.RecurringTransactionManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.RecurringTransaction;
import com.expensemanager.model.RecurringTransaction.Frequency;
import com.expensemanager.model.Transaction.TransactionType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/recurring")
public class RecurringController {
    private final RecurringTransactionManager recurringManager;
    private final TransactionManager transactionManager;

    public RecurringController(RecurringTransactionManager recurringManager, TransactionManager transactionManager) {
        this.recurringManager = recurringManager;
        this.transactionManager = transactionManager;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (RecurringTransaction r : recurringManager.getAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("type", r.getType().name());
            m.put("typeLabel", r.getType().getDisplayName());
            m.put("category", r.getCategory());
            m.put("paymentMethod", r.getPaymentMethod());
            m.put("amount", MoneyUtil.of(r.getAmount()));
            m.put("description", r.getDescription());
            m.put("frequency", r.getFrequency().name());
            m.put("frequencyLabel", r.getFrequency().getDisplayName());
            m.put("startDate", r.getStartDate().toString());
            m.put("endDate", r.getEndDate() != null ? r.getEndDate().toString() : null);
            m.put("lastGeneratedDate", r.getLastGeneratedDate() != null ? r.getLastGeneratedDate().toString() : null);
            m.put("active", r.isActive());
            result.add(m);
        }
        return result;
    }

    @PostMapping
    public ResponseEntity<List<Map<String, Object>>> create(@RequestBody Map<String, Object> body) {
        TransactionType type = TransactionType.fromString(String.valueOf(body.getOrDefault("type", "EXPENSE")));
        String category = String.valueOf(body.getOrDefault("category", "Others")).trim();
        String method = String.valueOf(body.getOrDefault("paymentMethod", "Bank Transfer")).trim();
        double amount = Double.parseDouble(String.valueOf(body.getOrDefault("amount", "0")));
        String desc = String.valueOf(body.getOrDefault("description", "")).trim();
        Frequency freq = Frequency.fromString(String.valueOf(body.getOrDefault("frequency", "MONTHLY")));
        LocalDate start = LocalDate.parse(String.valueOf(body.getOrDefault("startDate", LocalDate.now().toString())).trim());
        String rawEnd = body.get("endDate") != null ? String.valueOf(body.get("endDate")).trim() : "";
        LocalDate end = rawEnd.isEmpty() ? null : LocalDate.parse(rawEnd);

        RecurringTransaction rt = new RecurringTransaction(type, category, method, amount, desc, freq, start, end, true);
        recurringManager.addRecurring(rt);
        recurringManager.processDueTransactions(transactionManager);
        return ResponseEntity.status(HttpStatus.CREATED).body(list());
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<List<Map<String, Object>>> toggle(@PathVariable String id) {
        return recurringManager.toggleActive(id) ? ResponseEntity.ok(list()) : ResponseEntity.notFound().build();
    }

    @PostMapping("/process")
    public Map<String, Object> processDue() {
        int generated = recurringManager.processDueTransactions(transactionManager);
        return Map.of("generatedCount", generated, "items", list());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        return recurringManager.deleteRecurring(id) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
