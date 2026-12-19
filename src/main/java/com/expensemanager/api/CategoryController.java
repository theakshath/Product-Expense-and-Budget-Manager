package com.expensemanager.api;

import com.expensemanager.dto.DomainDtos.CategoryRequest;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.security.CurrentUserService;
import com.expensemanager.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryService categoryService;
    private final CurrentUserService currentUserService;

    public CategoryController(CategoryService categoryService, CurrentUserService currentUserService) {
        this.categoryService = categoryService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return categoryService.list(currentUserService.requireUserId());
    }

    @PostMapping
    public ResponseEntity<List<Map<String, Object>>> create(@Valid @RequestBody CategoryRequest req) {
        UserEntity user = currentUserService.requireUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.create(user, req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<List<Map<String, Object>>> update(@PathVariable UUID id,
                                                            @Valid @RequestBody CategoryRequest req) {
        return ResponseEntity.ok(categoryService.update(currentUserService.requireUserId(), id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        categoryService.delete(currentUserService.requireUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
