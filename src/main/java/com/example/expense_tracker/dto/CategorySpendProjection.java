package com.example.expense_tracker.dto;

import java.math.BigDecimal;

public interface CategorySpendProjection {

    String getCategory();

    BigDecimal getTotalAmount();
}
