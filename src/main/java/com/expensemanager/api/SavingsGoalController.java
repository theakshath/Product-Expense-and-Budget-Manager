package com.expensemanager.api;

import com.expensemanager.dto.DomainDtos.ContributeRequest;
import com.expensemanager.dto.DomainDtos.SavingsGoalRequest;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.SavingsGoalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/goals")
public class SavingsGoalController {
    private final SavingsGoalService goalService;
    private final CurrentUserService currentUserService;

    public SavingsGoalController(SavingsGoalService goalService, CurrentUserService currentUserService) {
        this.goalService = goalService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return goalService.list(currentUserService.requireUserId());
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody SavingsGoalRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(goalService.create(user, req));
    }

    @PostMapping("/{id}/contribute")
    public ResponseEntity<List<Map<String, Object>>> contribute(@PathVariable UUID id,
                                                                @Valid @RequestBody ContributeRequest req) {
        return ResponseEntity.ok(goalService.contribute(currentUserService.requireUserId(), id, req.amount()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<List<Map<String, Object>>> update(@PathVariable UUID id,
                                                            @Valid @RequestBody SavingsGoalRequest req) {
        return ResponseEntity.ok(goalService.update(currentUserService.requireUserId(), id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        goalService.delete(currentUserService.requireUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
