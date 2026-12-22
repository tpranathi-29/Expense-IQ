package com.example.expense_tracker.dto;

import java.math.BigDecimal;

public interface MonthlyExpenseAggregate {

    Integer getYear();

    Integer getMonthNumber();

    BigDecimal getTotalAmount();
}
