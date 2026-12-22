package com.example.expense_tracker.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpenseDtoJsonTest {

    private final ObjectMapper objectMapper =
            new ObjectMapper()
                    .registerModule(new JavaTimeModule())
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void requestUsesExistingJsonNamesAndKeepsDecimalPrecision() throws Exception {
        String json = """
                {
                  "title": "Lunch",
                  "amount": 12.34,
                  "category": "Food",
                  "type": "Expense",
                  "date": "2026-11-26",
                  "description": "Meal"
                }
                """;

        ExpenseRequest request =
                objectMapper.readValue(json, ExpenseRequest.class);

        assertEquals("Lunch", request.title());
        assertEquals(new BigDecimal("12.34"), request.amount());
        assertEquals("Food", request.category());
        assertEquals("Expense", request.type());
        assertEquals(LocalDate.of(2026, 11, 26), request.date());
        assertEquals("Meal", request.description());
    }

    @Test
    void responseKeepsExistingJsonNamesWithoutExposingUser() {
        ExpenseResponse response = new ExpenseResponse(
                7L,
                "Lunch",
                new BigDecimal("12.34"),
                "Food",
                "Expense",
                LocalDate.of(2026, 11, 26),
                "Meal",
                "receipt.jpg",
                null);

        JsonNode json = objectMapper.valueToTree(response);

        assertTrue(json.has("id"));
        assertEquals("Lunch", json.get("title").asText());
        assertEquals(new BigDecimal("12.34"), json.get("amount").decimalValue());
        assertEquals("Food", json.get("category").asText());
        assertEquals("Expense", json.get("type").asText());
        assertEquals("2026-11-26", json.get("date").asText());
        assertEquals("Meal", json.get("description").asText());
        assertEquals("receipt.jpg", json.get("receipt").asText());
        assertFalse(json.has("user"));
    }
}
