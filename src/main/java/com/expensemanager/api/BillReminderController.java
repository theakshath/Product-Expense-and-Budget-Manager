package com.expensemanager.api;

import com.expensemanager.dto.DomainDtos.BillReminderRequest;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.BillReminderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/bills")
public class BillReminderController {
    private final BillReminderService billService;
    private final CurrentUserService currentUserService;

    public BillReminderController(BillReminderService billService, CurrentUserService currentUserService) {
        this.billService = billService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return billService.list(currentUserService.requireUserId());
    }

    @PostMapping
    public ResponseEntity<List<Map<String, Object>>> create(@Valid @RequestBody BillReminderRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(billService.create(user, req));
    }

    @PatchMapping("/{id}/pay")
    public ResponseEntity<List<Map<String, Object>>> markPaid(@PathVariable UUID id) {
        return ResponseEntity.ok(billService.markPaid(currentUserService.requireUserId(), id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        billService.delete(currentUserService.requireUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
