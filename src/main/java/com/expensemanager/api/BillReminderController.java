package com.expensemanager.api;

import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.model.BillReminder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/bills")
public class BillReminderController {
    private final BillReminderManager billManager;

    public BillReminderController(BillReminderManager billManager) {
        this.billManager = billManager;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (BillReminder b : billManager.getAllBills()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("title", b.getTitle());
            m.put("category", b.getCategory());
            m.put("amount", MoneyUtil.of(b.getAmount()));
            m.put("dueDate", b.getDueDate().toString());
            m.put("reminderDate", b.getReminderDate().toString());
            m.put("paid", b.isPaid());
            m.put("overdue", b.isOverdue());
            m.put("paidDate", b.getPaidDate() != null ? b.getPaidDate().toString() : null);
            result.add(m);
        }
        return result;
    }

    @PostMapping
    public ResponseEntity<List<Map<String, Object>>> create(@RequestBody Map<String, Object> body) {
        String title = String.valueOf(body.getOrDefault("title", "")).trim();
        String category = String.valueOf(body.getOrDefault("category", "Bills")).trim();
        double amount = Double.parseDouble(String.valueOf(body.getOrDefault("amount", "0")));
        LocalDate due = LocalDate.parse(String.valueOf(body.getOrDefault("dueDate", LocalDate.now().plusDays(5).toString())).trim());
        LocalDate rem = LocalDate.parse(String.valueOf(body.getOrDefault("reminderDate", due.minusDays(2).toString())).trim());
        billManager.addBill(new BillReminder(title, category, amount, due, rem));
        return ResponseEntity.status(HttpStatus.CREATED).body(list());
    }

    @PatchMapping("/{id}/pay")
    public ResponseEntity<List<Map<String, Object>>> markPaid(@PathVariable String id) {
        return billManager.markAsPaid(id) ? ResponseEntity.ok(list()) : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        return billManager.deleteBill(id) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
