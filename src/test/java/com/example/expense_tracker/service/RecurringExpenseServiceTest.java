package com.example.expense_tracker.service;

import com.example.expense_tracker.model.Expense;
import com.example.expense_tracker.model.RecurrenceFrequency;
import com.example.expense_tracker.model.RecurringExpense;
import com.example.expense_tracker.model.User;
import com.example.expense_tracker.repository.ExpenseRepository;
import com.example.expense_tracker.repository.RecurringExpenseRepository;
import com.example.expense_tracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecurringExpenseServiceTest {

    @Mock
    private RecurringExpenseRepository recurringExpenseRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RecurringExpenseService service;

    @Test
    void processesMissedMonthlyOccurrencesWithoutMonthEndDrift() {
        User user = new User();
        user.setId(7L);
        user.setEmail("owner@example.com");

        RecurringExpense recurringExpense = new RecurringExpense();
        recurringExpense.setId(3L);
        recurringExpense.setTitle("Rent");
        recurringExpense.setAmount(new BigDecimal("900.00"));
        recurringExpense.setCategory("Housing");
        recurringExpense.setDescription("Monthly rent");
        recurringExpense.setFrequency(RecurrenceFrequency.MONTHLY);
        recurringExpense.setNextRunDate(LocalDate.of(2026, 1, 31));
        recurringExpense.setDayOfMonth(31);
        recurringExpense.setActive(true);
        recurringExpense.setUser(user);
        when(recurringExpenseRepository.findDueForUpdate(
                LocalDate.of(2026, 3, 31)))
                .thenReturn(List.of(recurringExpense));

        int createdCount = service.processDueExpenses(
                LocalDate.of(2026, 3, 31));

        assertEquals(3, createdCount);
        ArgumentCaptor<Expense> expenseCaptor =
                ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository, times(3)).save(expenseCaptor.capture());
        assertEquals(
                List.of(
                        LocalDate.of(2026, 1, 31),
                        LocalDate.of(2026, 2, 28),
                        LocalDate.of(2026, 3, 31)),
                expenseCaptor.getAllValues().stream()
                        .map(Expense::getDate)
                        .toList());
        assertEquals(LocalDate.of(2026, 4, 30), recurringExpense.getNextRunDate());
        verify(recurringExpenseRepository).save(recurringExpense);
    }
}
