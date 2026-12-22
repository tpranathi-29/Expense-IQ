package com.example.expense_tracker.service;

import com.example.expense_tracker.dto.BudgetRequest;
import com.example.expense_tracker.dto.BudgetStatusResponse;
import com.example.expense_tracker.dto.CategorySpendProjection;
import com.example.expense_tracker.exception.ResourceNotFoundException;
import com.example.expense_tracker.model.ExpenseGroup;
import com.example.expense_tracker.model.MonthlyBudget;
import com.example.expense_tracker.model.User;
import com.example.expense_tracker.repository.ExpenseGroupRepository;
import com.example.expense_tracker.repository.ExpenseRepository;
import com.example.expense_tracker.repository.MonthlyBudgetRepository;
import com.example.expense_tracker.repository.SharedExpenseRepository;
import com.example.expense_tracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BudgetService {

    private final MonthlyBudgetRepository budgetRepository;
    private final ExpenseRepository expenseRepository;
    private final SharedExpenseRepository sharedExpenseRepository;
    private final UserRepository userRepository;
    private final ExpenseGroupRepository groupRepository;

    public BudgetService(
            MonthlyBudgetRepository budgetRepository,
            ExpenseRepository expenseRepository,
            SharedExpenseRepository sharedExpenseRepository,
            UserRepository userRepository,
            ExpenseGroupRepository groupRepository) {
        this.budgetRepository = budgetRepository;
        this.expenseRepository = expenseRepository;
        this.sharedExpenseRepository = sharedExpenseRepository;
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
    }

    @Transactional(readOnly = true)
    public List<BudgetStatusResponse> getPersonalStatuses(
            String email,
            String month) {
        User user = user(email);
        YearMonth period = parseMonth(month);
        return statuses(
                budgetRepository.findByUser_IdOrderByCategoryAsc(user.getId()),
                spendingByCategory(expenseRepository.getCategorySpending(
                        user.getId(), period.atDay(1), period.plusMonths(1).atDay(1))),
                period);
    }

    @Transactional
    public BudgetStatusResponse savePersonalBudget(
            BudgetRequest request,
            String email) {
        User user = user(email);
        String category = request.category().trim();

        MonthlyBudget budget = budgetRepository
                .findByUser_IdAndCategoryIgnoreCase(user.getId(), category)
                .orElseGet(MonthlyBudget::new);
        budget.setUser(user);
        budget.setGroup(null);
        budget.setCategory(category);
        budget.setAmount(request.amount());

        MonthlyBudget saved = budgetRepository.save(budget);
        return personalStatus(saved, user.getId(), YearMonth.now());
    }

    @Transactional
    public void deletePersonalBudget(Long budgetId, String email) {
        User user = user(email);
        MonthlyBudget budget = budgetRepository
                .findByIdAndUser_Id(budgetId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));
        budgetRepository.delete(budget);
    }

    @Transactional(readOnly = true)
    public List<BudgetStatusResponse> getGroupStatuses(
            Long groupId,
            String email,
            String month) {
        ExpenseGroup group = memberGroup(groupId, email);
        YearMonth period = parseMonth(month);
        return statuses(
                budgetRepository.findByGroup_IdOrderByCategoryAsc(groupId),
                spendingByCategory(sharedExpenseRepository.getCategorySpending(
                        groupId, period.atDay(1), period.plusMonths(1).atDay(1))),
                period);
    }

    @Transactional
    public BudgetStatusResponse saveGroupBudget(
            Long groupId,
            BudgetRequest request,
            String email) {
        ExpenseGroup group = memberGroup(groupId, email);
        String category = request.category().trim();

        MonthlyBudget budget = budgetRepository
                .findByGroup_IdAndCategoryIgnoreCase(groupId, category)
                .orElseGet(MonthlyBudget::new);
        budget.setUser(null);
        budget.setGroup(group);
        budget.setCategory(category);
        budget.setAmount(request.amount());

        MonthlyBudget saved = budgetRepository.save(budget);
        return groupStatus(saved, groupId, YearMonth.now());
    }

    @Transactional
    public void deleteGroupBudget(Long groupId, Long budgetId, String email) {
        memberGroup(groupId, email);
        MonthlyBudget budget = budgetRepository
                .findByIdAndGroup_Id(budgetId, groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));
        budgetRepository.delete(budget);
    }

    @Transactional(readOnly = true)
    public String personalBudgetWarning(
            Long userId,
            String category,
            LocalDate date) {
        MonthlyBudget budget = budgetRepository
                .findByUser_IdAndCategoryIgnoreCase(userId, category)
                .orElse(null);
        if (budget == null) {
            return null;
        }

        YearMonth period = YearMonth.from(date);
        BigDecimal spent = spendingByCategory(expenseRepository.getCategorySpending(
                userId, period.atDay(1), period.plusMonths(1).atDay(1)))
                .getOrDefault(normalize(category), BigDecimal.ZERO);
        return warning(budget.getAmount(), spent, category, period);
    }

    @Transactional(readOnly = true)
    public String groupBudgetWarning(
            Long groupId,
            String category,
            LocalDate date) {
        MonthlyBudget budget = budgetRepository
                .findByGroup_IdAndCategoryIgnoreCase(groupId, category)
                .orElse(null);
        if (budget == null) {
            return null;
        }

        YearMonth period = YearMonth.from(date);
        BigDecimal spent = spendingByCategory(sharedExpenseRepository.getCategorySpending(
                groupId, period.atDay(1), period.plusMonths(1).atDay(1)))
                .getOrDefault(normalize(category), BigDecimal.ZERO);
        return warning(budget.getAmount(), spent, category, period);
    }

    private BudgetStatusResponse personalStatus(
            MonthlyBudget budget,
            Long userId,
            YearMonth period) {
        BigDecimal spent = spendingByCategory(expenseRepository.getCategorySpending(
                userId, period.atDay(1), period.plusMonths(1).atDay(1)))
                .getOrDefault(normalize(budget.getCategory()), BigDecimal.ZERO);
        return status(budget, spent, period);
    }

    private BudgetStatusResponse groupStatus(
            MonthlyBudget budget,
            Long groupId,
            YearMonth period) {
        BigDecimal spent = spendingByCategory(sharedExpenseRepository.getCategorySpending(
                groupId, period.atDay(1), period.plusMonths(1).atDay(1)))
                .getOrDefault(normalize(budget.getCategory()), BigDecimal.ZERO);
        return status(budget, spent, period);
    }

    private List<BudgetStatusResponse> statuses(
            List<MonthlyBudget> budgets,
            Map<String, BigDecimal> spending,
            YearMonth period) {
        return budgets.stream()
                .map(budget -> status(
                        budget,
                        spending.getOrDefault(
                                normalize(budget.getCategory()),
                                BigDecimal.ZERO),
                        period))
                .toList();
    }

    private BudgetStatusResponse status(
            MonthlyBudget budget,
            BigDecimal spent,
            YearMonth period) {
        boolean overBudget = spent.compareTo(budget.getAmount()) > 0;
        return new BudgetStatusResponse(
                budget.getId(),
                budget.getCategory(),
                period.toString(),
                budget.getAmount(),
                spent,
                budget.getAmount().subtract(spent),
                overBudget,
                overBudget
                        ? "Monthly budget exceeded for " + budget.getCategory() + "."
                        : null);
    }

    private String warning(
            BigDecimal limit,
            BigDecimal spent,
            String category,
            YearMonth period) {
        return spent.compareTo(limit) > 0
                ? "Monthly budget exceeded for " + category + " in " + period + "."
                : null;
    }

    private Map<String, BigDecimal> spendingByCategory(
            List<CategorySpendProjection> spending) {
        return spending.stream().collect(Collectors.toMap(
                item -> normalize(item.getCategory()),
                CategorySpendProjection::getTotalAmount,
                BigDecimal::add));
    }

    private User user(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private ExpenseGroup memberGroup(Long groupId, String email) {
        ExpenseGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));
        if (group.getMembers().stream()
                .noneMatch(member -> member.getEmail().equalsIgnoreCase(email))) {
            throw new ResourceNotFoundException("You are not a member of this group");
        }
        return group;
    }

    private YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Month must use YYYY-MM format");
        }
    }

    private String normalize(String category) {
        return category.toLowerCase(Locale.ROOT);
    }
}
