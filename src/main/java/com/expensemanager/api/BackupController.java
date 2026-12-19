package com.expensemanager.api;

import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.BackupMigrationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/backup")
public class BackupController {
    private final BackupMigrationService backupService;
    private final CurrentUserService currentUserService;

    public BackupController(BackupMigrationService backupService, CurrentUserService currentUserService) {
        this.backupService = backupService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> exportBundle() {
        Map<String, Object> bundle = backupService.exportUserBundle(currentUserService.requireUser());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=expense_manager_backup.json")
                .contentType(MediaType.APPLICATION_JSON)
                .body(bundle);
    }

    @PostMapping("/import")
    public Map<String, Integer> importBundle(@RequestBody Map<String, Object> bundle) {
        return backupService.importUserBundle(currentUserService.requireUser(), bundle);
    }
}
