package com.example.expense_tracker.service;

import com.example.expense_tracker.dto.RecurringExpenseRequest;
import com.example.expense_tracker.dto.RecurringExpenseResponse;
import com.example.expense_tracker.exception.ResourceNotFoundException;
import com.example.expense_tracker.model.Expense;
import com.example.expense_tracker.model.RecurrenceFrequency;
import com.example.expense_tracker.model.RecurringExpense;
import com.example.expense_tracker.model.User;
import com.example.expense_tracker.repository.ExpenseRepository;
import com.example.expense_tracker.repository.RecurringExpenseRepository;
import com.example.expense_tracker.repository.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class RecurringExpenseService {

    private final RecurringExpenseRepository recurringExpenseRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    public RecurringExpenseService(
            RecurringExpenseRepository recurringExpenseRepository,
            ExpenseRepository expenseRepository,
            UserRepository userRepository) {
        this.recurringExpenseRepository = recurringExpenseRepository;
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<RecurringExpenseResponse> list(String email) {
        User user = user(email);
        return recurringExpenseRepository
                .findByUser_IdOrderByNextRunDateAsc(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RecurringExpenseResponse create(
            RecurringExpenseRequest request,
            String email) {
        if (request.endDate() != null
                && request.endDate().isBefore(request.nextRunDate())) {
            throw new IllegalArgumentException(
                    "End date cannot be before the first scheduled date");
        }

        User user = user(email);
        RecurringExpense recurringExpense = new RecurringExpense();
        recurringExpense.setTitle(request.title().trim());
        recurringExpense.setAmount(request.amount());
        recurringExpense.setCategory(request.category().trim());
        recurringExpense.setDescription(request.description().trim());
        recurringExpense.setFrequency(request.frequency());
        recurringExpense.setNextRunDate(request.nextRunDate());
        recurringExpense.setDayOfMonth(request.nextRunDate().getDayOfMonth());
        recurringExpense.setEndDate(request.endDate());
        recurringExpense.setActive(true);
        recurringExpense.setUser(user);
        return toResponse(recurringExpenseRepository.save(recurringExpense));
    }

    @Transactional
    public void deactivate(Long recurringExpenseId, String email) {
        User user = user(email);
        RecurringExpense recurringExpense = recurringExpenseRepository
                .findById(recurringExpenseId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Recurring expense not found"));
        if (!recurringExpense.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Recurring expense not found");
        }
        recurringExpense.setActive(false);
        recurringExpenseRepository.save(recurringExpense);
    }

    @Scheduled(cron = "${recurring-expenses.cron:0 0 2 * * *}")
    @Transactional
    public void runScheduledExpenses() {
        processDueExpenses(LocalDate.now());
    }

    @Transactional
    public int processDueExpenses(LocalDate today) {
        int createdCount = 0;
        for (RecurringExpense recurringExpense
                : recurringExpenseRepository.findDueForUpdate(today)) {
            LocalDate dueDate = recurringExpense.getNextRunDate();
            while (!dueDate.isAfter(today)
                    && (recurringExpense.getEndDate() == null
                    || !dueDate.isAfter(recurringExpense.getEndDate()))) {
                createExpense(recurringExpense, dueDate);
                createdCount++;
                dueDate = nextDate(recurringExpense, dueDate);
            }

            recurringExpense.setNextRunDate(dueDate);
            if (recurringExpense.getEndDate() != null
                    && dueDate.isAfter(recurringExpense.getEndDate())) {
                recurringExpense.setActive(false);
            }
            recurringExpenseRepository.save(recurringExpense);
        }
        return createdCount;
    }

    private void createExpense(
            RecurringExpense recurringExpense,
            LocalDate date) {
        Expense expense = new Expense();
        expense.setTitle(recurringExpense.getTitle());
        expense.setAmount(recurringExpense.getAmount());
        expense.setCategory(recurringExpense.getCategory());
        expense.setType("Expense");
        expense.setDate(date);
        expense.setDescription(recurringExpense.getDescription());
        expense.setUser(recurringExpense.getUser());
        expenseRepository.save(expense);
    }

    private LocalDate nextDate(
            RecurringExpense recurringExpense,
            LocalDate currentDate) {
        if (recurringExpense.getFrequency() == RecurrenceFrequency.WEEKLY) {
            return currentDate.plusWeeks(1);
        }

        YearMonth nextMonth = YearMonth.from(currentDate).plusMonths(1);
        return nextMonth.atDay(Math.min(
                recurringExpense.getDayOfMonth(),
                nextMonth.lengthOfMonth()));
    }

    private User user(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private RecurringExpenseResponse toResponse(
            RecurringExpense recurringExpense) {
        return new RecurringExpenseResponse(
                recurringExpense.getId(),
                recurringExpense.getTitle(),
                recurringExpense.getAmount(),
                recurringExpense.getCategory(),
                recurringExpense.getDescription(),
                recurringExpense.getFrequency(),
                recurringExpense.getNextRunDate(),
                recurringExpense.getEndDate(),
                recurringExpense.isActive());
    }
}
