package com.expensemanager.api;

import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.model.SavingsGoal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/goals")
public class SavingsGoalController {
    private final SavingsGoalManager goalManager;

    public SavingsGoalController(SavingsGoalManager goalManager) {
        this.goalManager = goalManager;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (SavingsGoal g : goalManager.getAllGoals()) {
            result.add(toDto(g));
        }
        return result;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        double target = Double.parseDouble(String.valueOf(body.getOrDefault("targetAmount", "0")));
        double current = Double.parseDouble(String.valueOf(body.getOrDefault("currentAmount", "0")));
        String rawDate = body.get("targetDate") != null ? String.valueOf(body.get("targetDate")).trim() : "";
        LocalDate targetDate = rawDate.isEmpty() ? null : LocalDate.parse(rawDate);
        SavingsGoal goal = new SavingsGoal(name, target, current, targetDate);
        goalManager.addGoal(goal);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(goal));
    }

    @PostMapping("/{id}/contribute")
    public ResponseEntity<List<Map<String, Object>>> contribute(@PathVariable String id, @RequestBody Map<String, Object> body) {
        double amount = Double.parseDouble(String.valueOf(body.getOrDefault("amount", "0")));
        if (!goalManager.addContribution(id, amount)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(list());
    }

    @PutMapping("/{id}")
    public ResponseEntity<List<Map<String, Object>>> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        SavingsGoal existing = goalManager.getAllGoals().stream().filter(g -> g.getId().equals(id)).findFirst().orElse(null);
        if (existing == null) return ResponseEntity.notFound().build();
        String name = String.valueOf(body.getOrDefault("name", existing.getName())).trim();
        double target = Double.parseDouble(String.valueOf(body.getOrDefault("targetAmount", existing.getTargetAmount())));
        double current = Double.parseDouble(String.valueOf(body.getOrDefault("currentAmount", existing.getCurrentAmount())));
        String rawDate = body.get("targetDate") != null ? String.valueOf(body.get("targetDate")).trim() : "";
        LocalDate targetDate = rawDate.isEmpty() ? existing.getTargetDate() : LocalDate.parse(rawDate);
        goalManager.updateGoal(id, name, target, current, targetDate);
        return ResponseEntity.ok(list());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        return goalManager.deleteGoal(id) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    private Map<String, Object> toDto(SavingsGoal g) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", g.getId());
        m.put("name", g.getName());
        m.put("targetAmount", MoneyUtil.of(g.getTargetAmount()));
        m.put("currentAmount", MoneyUtil.of(g.getCurrentAmount()));
        m.put("remainingAmount", MoneyUtil.of(g.getRemainingAmount()));
        m.put("percentage", MoneyUtil.pct(MoneyUtil.of(g.getCurrentAmount()), MoneyUtil.of(g.getTargetAmount())));
        m.put("targetDate", g.getTargetDate() != null ? g.getTargetDate().toString() : null);
        return m;
    }
}
