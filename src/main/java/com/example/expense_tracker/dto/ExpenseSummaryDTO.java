package com.example.expense_tracker.dto;

import java.math.BigDecimal;

public class ExpenseSummaryDTO {

    private BigDecimal totalExpense;
    private int totalTransactions;

    public ExpenseSummaryDTO() {
    }

    public ExpenseSummaryDTO(BigDecimal totalExpense, int totalTransactions) {
        this.totalExpense = totalExpense;
        this.totalTransactions = totalTransactions;
    }

    public BigDecimal getTotalExpense() {
        return totalExpense;
    }

    public void setTotalExpense(BigDecimal totalExpense) {
        this.totalExpense = totalExpense;
    }

    public int getTotalTransactions() {
        return totalTransactions;
    }

    public void setTotalTransactions(int totalTransactions) {
        this.totalTransactions = totalTransactions;
    }
}