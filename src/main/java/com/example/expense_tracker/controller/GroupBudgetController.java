package com.example.expense_tracker.controller;

import com.example.expense_tracker.dto.BudgetRequest;
import com.example.expense_tracker.dto.BudgetStatusResponse;
import com.example.expense_tracker.service.BudgetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/groups/{groupId}/budgets")
public class GroupBudgetController {

    private final BudgetService budgetService;

    public GroupBudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<List<BudgetStatusResponse>> listBudgets(
            @PathVariable Long groupId,
            @RequestParam(required = false) String month,
            Authentication authentication) {
        return ResponseEntity.ok(
                budgetService.getGroupStatuses(
                        groupId, authentication.getName(), month));
    }

    @GetMapping("/status")
    public ResponseEntity<List<BudgetStatusResponse>> budgetStatus(
            @PathVariable Long groupId,
            @RequestParam(required = false) String month,
            Authentication authentication) {
        return ResponseEntity.ok(
                budgetService.getGroupStatuses(
                        groupId, authentication.getName(), month));
    }

    @PostMapping
    public ResponseEntity<BudgetStatusResponse> saveBudget(
            @PathVariable Long groupId,
            @Valid @RequestBody BudgetRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                budgetService.saveGroupBudget(
                        groupId, request, authentication.getName()));
    }

    @DeleteMapping("/{budgetId}")
    public ResponseEntity<Void> deleteBudget(
            @PathVariable Long groupId,
            @PathVariable Long budgetId,
            Authentication authentication) {
        budgetService.deleteGroupBudget(
                groupId, budgetId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
