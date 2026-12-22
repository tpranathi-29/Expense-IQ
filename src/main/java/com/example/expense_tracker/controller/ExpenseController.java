package com.example.expense_tracker.controller;

import com.example.expense_tracker.dto.ExpenseRequest;
import com.example.expense_tracker.dto.ExpenseResponse;
import com.example.expense_tracker.dto.ExpenseSummaryDTO;
import com.example.expense_tracker.dto.MonthlyExpenseProjection;
import com.example.expense_tracker.dto.ReceiptOcrResult;
import com.example.expense_tracker.service.ExpenseService;
import com.example.expense_tracker.service.ReceiptStorageService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/expenses")
@Tag(name = "Expense Controller")
@SecurityRequirement(name = "Bearer Authentication")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    // =====================================================
    // Add Expense
    // =====================================================

    @PostMapping
    public ResponseEntity<ExpenseResponse> addExpense(
            @Valid @RequestBody ExpenseRequest expense,
            Authentication authentication) {

        String email = authentication.getName();

        ExpenseResponse savedExpense = expenseService.addExpense(expense, email);

        return ResponseEntity.ok(savedExpense);
    }

    // =====================================================
    // Get All Expenses
    // =====================================================

    @GetMapping
    public ResponseEntity<List<ExpenseResponse>> getAllExpenses(
            Authentication authentication) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                expenseService.getAllExpenses(email)
        );
    }

    // =====================================================
    // Pagination
    // =====================================================

    @GetMapping("/page")
    public ResponseEntity<Page<ExpenseResponse>> getExpensesPage(
            Pageable pageable,
            Authentication authentication) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                expenseService.getExpenses(email, pageable)
        );
    }

    // =====================================================
    // Update Expense
    // =====================================================

    @PutMapping("/{id}")
    public ResponseEntity<ExpenseResponse> updateExpense(
            @PathVariable Long id,
            @Valid @RequestBody ExpenseRequest expense,
            Authentication authentication) {

        String email = authentication.getName();

        ExpenseResponse updatedExpense =
                expenseService.updateExpense(
                        id,
                        expense,
                        email
                );

        return ResponseEntity.ok(updatedExpense);
    }

    // =====================================================
    // Delete Expense
    // =====================================================

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteExpense(
            @PathVariable Long id,
            Authentication authentication) {

        String email = authentication.getName();

        expenseService.deleteExpense(id, email);

        return ResponseEntity.ok(
                "Expense deleted successfully!"
        );
    }

    // =====================================================
    // Dashboard Summary
    // =====================================================

    @GetMapping("/summary")
    public ResponseEntity<ExpenseSummaryDTO> getSummary(
            Authentication authentication) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                expenseService.getSummary(email)
        );
    }

    // =====================================================
    // Category Filter
    // =====================================================

    @GetMapping("/category/{category}")
    public ResponseEntity<List<ExpenseResponse>> getByCategory(
            @PathVariable String category,
            Authentication authentication) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                expenseService.getByCategory(
                        category,
                        email
                )
        );
    }

    // =====================================================
    // Search Expenses
    // =====================================================

    @GetMapping("/search")
    public ResponseEntity<List<ExpenseResponse>> searchExpenses(
            @RequestParam String keyword,
            Authentication authentication) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                expenseService.searchExpenses(
                        keyword,
                        email
                )
        );
    }

    // =====================================================
    // Monthly Expense Analytics
    // =====================================================

    @GetMapping("/monthly")
    public ResponseEntity<List<MonthlyExpenseProjection>> getMonthlyExpenses(
            Authentication authentication) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                expenseService.getMonthlyExpenses(email)
        );
    }

    // =====================================================
    // Analyze Receipt (OCR only, nothing is saved)
    // =====================================================

    @PostMapping("/receipt/ocr")
    public ResponseEntity<ReceiptOcrResult> analyzeReceipt(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {

        return ResponseEntity.ok(
                expenseService.analyzeReceipt(file, authentication.getName())
        );
    }

    // =====================================================
    // Upload Receipt
    // =====================================================

    @PostMapping("/{id}/receipt")
    public ResponseEntity<ReceiptOcrResult> uploadReceipt(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {

        String email = authentication.getName();

        ReceiptOcrResult result = expenseService.uploadReceipt(
                id,
                file,
                email
        );

        return ResponseEntity.ok(result);
    }

    // =====================================================
    // View / Download Receipt (only the owner can open it)
    // =====================================================

    @GetMapping("/{id}/receipt")
        public ResponseEntity<byte[]> downloadReceipt(
            @PathVariable Long id,
            Authentication authentication) {

        ReceiptStorageService.ReceiptFile receipt =
                expenseService.getReceiptFile(id, authentication.getName());

        ContentDisposition disposition = ContentDisposition
                .builder(receipt.inline() ? "inline" : "attachment")
                .filename(receipt.downloadName())
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(receipt.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(receipt.content());
    }

    // =====================================================
    // Download PDF Report
    // =====================================================

    @GetMapping("/report/pdf")
    public ResponseEntity<byte[]> downloadPdfReport(
            Authentication authentication) {

        String email = authentication.getName();

        byte[] pdf =
                expenseService.generatePdfReport(email);

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=Expense_Report.pdf"
                )
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping(value = "/export/csv", produces = "text/csv")
    public ResponseEntity<byte[]> downloadCsvExport(
            Authentication authentication) {

        byte[] csv = expenseService.generateCsvExport(authentication.getName());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("expenses.csv")
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

}