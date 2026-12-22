package com.example.expense_tracker.service;

import com.example.expense_tracker.dto.ExpenseRequest;
import com.example.expense_tracker.dto.ExpenseResponse;
import com.example.expense_tracker.dto.ExpenseSummaryDTO;
import com.example.expense_tracker.dto.MonthlyExpenseAggregate;
import com.example.expense_tracker.dto.MonthlyExpenseProjection;
import com.example.expense_tracker.dto.ReceiptOcrResult;
import com.example.expense_tracker.exception.ResourceNotFoundException;
import com.example.expense_tracker.model.Expense;
import com.example.expense_tracker.model.User;
import com.example.expense_tracker.pdf.PdfService;
import com.example.expense_tracker.repository.ExpenseRepository;
import com.example.expense_tracker.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final PdfService pdfService;
    private final ReceiptOcrService receiptOcrService;
    private final ReceiptStorageService receiptStorageService;
    private final BudgetService budgetService;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            PdfService pdfService,
            ReceiptOcrService receiptOcrService,
            ReceiptStorageService receiptStorageService,
            BudgetService budgetService) {

        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.pdfService = pdfService;
        this.receiptOcrService = receiptOcrService;
        this.receiptStorageService = receiptStorageService;
        this.budgetService = budgetService;
    }

    // =====================================================
    // Add Expense
    // =====================================================

    public ExpenseResponse addExpense(
            ExpenseRequest request,
            String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        Expense expense = new Expense();
        expense.setTitle(request.title());
        expense.setAmount(request.amount());
        expense.setCategory(request.category());
        expense.setType(request.type());
        expense.setDate(request.date());
        expense.setDescription(request.description());
        expense.setUser(user);

        Expense saved = expenseRepository.save(expense);
        return toResponse(saved, budgetWarningFor(saved));
    }

    // =====================================================
    // Get All Expenses
    // =====================================================

    public List<ExpenseResponse> getAllExpenses(String email) {

        return expenseRepository.findByUserEmail(email).stream()
                .map(this::toResponse)
                .toList();
    }

    // =====================================================
    // Pagination
    // =====================================================

    public Page<ExpenseResponse> getExpenses(
            String email,
            Pageable pageable) {

        return expenseRepository.findByUserEmail(
                email,
                pageable
        ).map(this::toResponse);
    }

    // =====================================================
    // Get Expense By Id
    // =====================================================

    public Expense getExpenseById(
            Long id,
            String email) {

        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Expense not found"));

        if (!expense.getUser().getEmail().equals(email)) {
            throw new AccessDeniedException("Access denied");
        }

        return expense;
    }

    // =====================================================
    // Update Expense
    // =====================================================

    public ExpenseResponse updateExpense(
            Long id,
            ExpenseRequest request,
            String email) {

        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Expense not found"));

        if (!expense.getUser().getEmail().equals(email)) {
            throw new AccessDeniedException("Access denied");
        }

        expense.setTitle(request.title());
        expense.setAmount(request.amount());
        expense.setCategory(request.category());
        expense.setType(request.type());
        expense.setDate(request.date());
        expense.setDescription(request.description());

        Expense saved = expenseRepository.save(expense);
        return toResponse(saved, budgetWarningFor(saved));
    }

    // =====================================================
    // Delete Expense (also removes its receipt file)
    // =====================================================

    public void deleteExpense(
            Long id,
            String email) {

        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Expense not found"));

        if (!expense.getUser().getEmail().equals(email)) {
            throw new AccessDeniedException("Access denied");
        }

        String receiptFileName = expense.getReceipt();

        expenseRepository.delete(expense);

        if (receiptFileName != null) {
            receiptStorageService.delete(receiptFileName);
        }
    }

    // =====================================================
    // Dashboard Summary
    // =====================================================

    public ExpenseSummaryDTO getSummary(String email) {

        BigDecimal totalAmount = expenseRepository.getTotalAmount(email);

        Long totalTransactions =
                expenseRepository.getTotalTransactions(email);

        return new ExpenseSummaryDTO(
                totalAmount == null ? BigDecimal.ZERO : totalAmount,
                totalTransactions == null ? 0 : totalTransactions.intValue()
        );
    }

    private ExpenseResponse toResponse(Expense expense) {
        return toResponse(expense, null);
    }

    private ExpenseResponse toResponse(
            Expense expense,
            String budgetWarning) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getTitle(),
                expense.getAmount(),
                expense.getCategory(),
                expense.getType(),
                expense.getDate(),
                expense.getDescription(),
                expense.getReceipt(),
                budgetWarning);
    }

    private String budgetWarningFor(Expense expense) {
        if (!"Expense".equalsIgnoreCase(expense.getType())) {
            return null;
        }
        return budgetService.personalBudgetWarning(
                expense.getUser().getId(),
                expense.getCategory(),
                expense.getDate());
    }

    // =====================================================
    // Category Filter
    // =====================================================

    public List<ExpenseResponse> getByCategory(
            String category,
            String email) {

        return expenseRepository.findByCategoryAndUserEmail(
                category,
                email
        ).stream().map(this::toResponse).toList();
    }

    // =====================================================
    // Search Expenses
    // =====================================================

    public List<ExpenseResponse> searchExpenses(
            String keyword,
            String email) {

        return expenseRepository.searchExpenses(
                keyword,
                email
        ).stream().map(this::toResponse).toList();
    }

    // =====================================================
    // Monthly Expense Analytics
    // =====================================================

    public List<MonthlyExpenseProjection> getMonthlyExpenses(
            String email) {

        return expenseRepository.getMonthlyExpenseAggregates(email).stream()
                .map(month -> new MonthlyExpenseProjection(
                        String.format(
                                Locale.ROOT,
                                "%04d-%02d",
                                month.getYear(),
                                month.getMonthNumber()),
                        month.getTotalAmount()))
                .toList();
    }

    // =====================================================
    // Upload Receipt
    // =====================================================

    public ReceiptOcrResult uploadReceipt(
            Long id,
            MultipartFile file,
            String email) {

        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Expense not found"));

        if (!expense.getUser().getEmail().equals(email)) {
            throw new AccessDeniedException("Access denied");
        }

        // Checks the real file type, then saves it under a UUID name.
        // Throws an error (HTTP 400) if the file is not JPG or PNG.
        ReceiptStorageService.StoredReceipt stored =
                receiptStorageService.store(file);

        String previousReceipt = expense.getReceipt();

        expense.setReceipt(stored.fileName());

        try {
            expenseRepository.save(expense);
        } catch (RuntimeException exception) {
            // Database save failed: do not leave an unused file behind
            receiptStorageService.delete(stored.fileName());
            throw exception;
        }

        // The old receipt is replaced, so remove its file
        if (previousReceipt != null) {
            receiptStorageService.delete(previousReceipt);
        }

        Path temporaryFile = receiptStorageService.saveTemporaryImage(file);
        ReceiptOcrData ocr;
        try {
            ocr = receiptOcrService.extract(temporaryFile);
        } finally {
            receiptStorageService.deleteTemporary(temporaryFile);
        }

        return new ReceiptOcrResult(
                stored.fileName(),
                ocr.merchant(),
                ocr.amount(),
                ocr.rawText(),
                ocr.message() == null
                        ? "Receipt uploaded and analyzed."
                        : ocr.message());
    }
    public ReceiptOcrResult analyzeReceipt(MultipartFile file, String email) {
        Path temporaryFile = receiptStorageService.saveTemporaryImage(file);
        try {
            ReceiptOcrData ocr =
                    receiptOcrService.extract(temporaryFile);
            return new ReceiptOcrResult(
                    null,
                    ocr.merchant(),
                    ocr.amount(),
                    ocr.rawText(),
                    ocr.message() == null
                            ? "Receipt analyzed."
                            : ocr.message());

        } finally {

            receiptStorageService.deleteTemporary(temporaryFile);
        }
    }

    // =====================================================
    // Get Receipt File (only the owner of the expense)
    // =====================================================

    public ReceiptStorageService.ReceiptFile getReceiptFile(
            Long id,
            String email) {

        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Expense not found"));

        if (!expense.getUser().getEmail().equals(email)) {
            throw new AccessDeniedException("Access denied");
        }

        if (expense.getReceipt() == null
                || expense.getReceipt().isBlank()) {

            throw new ResourceNotFoundException(
                    "No receipt uploaded for this expense");
        }

        return receiptStorageService.load(expense.getReceipt());
    }

    // =====================================================
    // Generate PDF Report
    // =====================================================

    public byte[] generatePdfReport(String email) {

        List<Expense> expenses =
                expenseRepository.findByUserEmail(email);

        return pdfService.generateExpenseReport(
                expenses,
                email
        );
    }

    public byte[] generateCsvExport(String email) {
        StringBuilder csv = new StringBuilder(
                "id,title,amount,category,type,date,description\r\n");
        for (Expense expense : expenseRepository.findByUserEmail(email)) {
            csv.append(expense.getId()).append(',')
                    .append(csvText(expense.getTitle())).append(',')
                    .append(expense.getAmount().toPlainString()).append(',')
                    .append(csvText(expense.getCategory())).append(',')
                    .append(csvText(expense.getType())).append(',')
                    .append(expense.getDate()).append(',')
                    .append(csvText(expense.getDescription()))
                    .append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csvText(String value) {
        String safeValue = value == null ? "" : value;
        String firstSignificantCharacter = safeValue.stripLeading();
        if (firstSignificantCharacter.startsWith("=")
                || firstSignificantCharacter.startsWith("+")
                || firstSignificantCharacter.startsWith("-")
                || firstSignificantCharacter.startsWith("@")) {
            safeValue = "'" + safeValue;
        }
        return "\"" + safeValue.replace("\"", "\"\"") + "\"";
    }

}