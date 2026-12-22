package com.example.expense_tracker.service;

import com.example.expense_tracker.model.Expense;
import com.example.expense_tracker.pdf.PdfService;
import com.example.expense_tracker.repository.ExpenseRepository;
import com.example.expense_tracker.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExpenseServiceTest {

    @Test
    void exportsCsvWithEscapedFieldsAndFormulaSafeText() {
        ExpenseRepository expenseRepository = mock(ExpenseRepository.class);
        Expense expense = new Expense();
        expense.setId(42L);
        expense.setTitle("=2+2");
        expense.setAmount(new BigDecimal("12.30"));
        expense.setCategory("Food, Drinks");
        expense.setType("Expense");
        expense.setDate(LocalDate.of(2026, 11, 26));
        expense.setDescription("She said \"yes\"");
        when(expenseRepository.findByUserEmail("owner@example.com"))
                .thenReturn(List.of(expense));

        ExpenseService service = new ExpenseService(
                expenseRepository,
                mock(UserRepository.class),
                mock(PdfService.class),
                mock(ReceiptOcrService.class),
                mock(ReceiptStorageService.class),
                mock(BudgetService.class));

        String csv = new String(
                service.generateCsvExport("owner@example.com"),
                StandardCharsets.UTF_8);

        assertEquals(
                "id,title,amount,category,type,date,description\r\n"
                        + "42,\"'=2+2\",12.30,\"Food, Drinks\",\"Expense\","
                        + "2026-11-26,\"She said \"\"yes\"\"\"\r\n",
                csv);
    }
}
