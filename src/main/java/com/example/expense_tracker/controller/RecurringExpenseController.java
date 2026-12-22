package com.example.expense_tracker.controller;

import com.example.expense_tracker.dto.RecurringExpenseRequest;
import com.example.expense_tracker.dto.RecurringExpenseResponse;
import com.example.expense_tracker.service.RecurringExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/recurring-expenses")
public class RecurringExpenseController {

    private final RecurringExpenseService recurringExpenseService;

    public RecurringExpenseController(
            RecurringExpenseService recurringExpenseService) {
        this.recurringExpenseService = recurringExpenseService;
    }

    @GetMapping
    public ResponseEntity<List<RecurringExpenseResponse>> list(
            Authentication authentication) {
        return ResponseEntity.ok(
                recurringExpenseService.list(authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<RecurringExpenseResponse> create(
            @Valid @RequestBody RecurringExpenseRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                recurringExpenseService.create(request, authentication.getName()));
    }

    @DeleteMapping("/{recurringExpenseId}")
    public ResponseEntity<Void> deactivate(
            @PathVariable Long recurringExpenseId,
            Authentication authentication) {
        recurringExpenseService.deactivate(
                recurringExpenseId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
