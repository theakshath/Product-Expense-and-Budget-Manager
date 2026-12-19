package com.expensemanager.api;

import com.expensemanager.dto.DomainDtos.RecurringRequest;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.RecurringTransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/recurring")
public class RecurringController {
    private final RecurringTransactionService recurringService;
    private final CurrentUserService currentUserService;

    public RecurringController(RecurringTransactionService recurringService,
                               CurrentUserService currentUserService) {
        this.recurringService = recurringService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return recurringService.list(currentUserService.requireUserId());
    }

    @PostMapping
    public ResponseEntity<List<Map<String, Object>>> create(@Valid @RequestBody RecurringRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(recurringService.create(user, req));
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<List<Map<String, Object>>> toggle(@PathVariable UUID id) {
        return ResponseEntity.ok(recurringService.toggle(currentUserService.requireUserId(), id));
    }

    @PostMapping("/process")
    public Map<String, Object> processDue() {
        UUID userId = currentUserService.requireUserId();
        int generated = recurringService.processDueForUser(userId);
        return Map.of("generatedCount", generated, "items", recurringService.list(userId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        recurringService.delete(currentUserService.requireUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
