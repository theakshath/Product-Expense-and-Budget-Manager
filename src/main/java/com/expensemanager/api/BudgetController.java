package com.expensemanager.api;

import com.expensemanager.dto.DomainDtos.BudgetRequest;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.BudgetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {
    private final BudgetService budgetService;
    private final CurrentUserService currentUserService;

    public BudgetController(BudgetService budgetService, CurrentUserService currentUserService) {
        this.budgetService = budgetService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list(@RequestParam(required = false) String month) {
        YearMonth ym = (month != null && !month.isBlank()) ? YearMonth.parse(month.trim()) : YearMonth.now();
        return budgetService.listForMonth(currentUserService.requireUserId(), ym);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createOrUpdate(@Valid @RequestBody BudgetRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(budgetService.createOrUpdate(user, req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable UUID id, @Valid @RequestBody BudgetRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.ok(budgetService.update(user, id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        budgetService.delete(currentUserService.requireUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
