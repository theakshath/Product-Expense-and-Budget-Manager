package com.expensemanager.api;

import com.expensemanager.dto.DomainDtos.SettingsRequest;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsService settingsService;
    private final CurrentUserService currentUserService;

    public SettingsController(SettingsService settingsService, CurrentUserService currentUserService) {
        this.settingsService = settingsService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> get() {
        return settingsService.getDto(currentUserService.requireUser());
    }

    @PutMapping
    public Map<String, Object> update(@Valid @RequestBody SettingsRequest req) {
        return settingsService.update(currentUserService.requireUser(), req);
    }
}
