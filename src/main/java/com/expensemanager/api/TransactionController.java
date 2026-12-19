package com.expensemanager.api;

import com.expensemanager.dto.DomainDtos.TransactionRequest;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {
    private final TransactionService transactionService;
    private final CurrentUserService currentUserService;

    public TransactionController(TransactionService transactionService, CurrentUserService currentUserService) {
        this.transactionService = transactionService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "All") String type,
            @RequestParam(required = false, defaultValue = "All") String category,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false, defaultValue = "Date (Newest)") String sort) {

        LocalDate fromDate = (from != null && !from.isBlank()) ? LocalDate.parse(from.trim()) : null;
        LocalDate toDate = (to != null && !to.isBlank()) ? LocalDate.parse(to.trim()) : null;
        return transactionService.searchAndFilter(
                currentUserService.requireUserId(), query, type, category, fromDate, toDate, sort);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody TransactionRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.create(user, req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable UUID id, @Valid @RequestBody TransactionRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.ok(transactionService.update(user, id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        transactionService.delete(currentUserService.requireUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
