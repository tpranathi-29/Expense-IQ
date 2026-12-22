package com.example.expense_tracker.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void illegalArgumentDoesNotExposeExceptionMessage() {
        var response = handler.handleIllegalArgumentException(
                new IllegalArgumentException("internal implementation detail"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Invalid request.", response.getBody().getMessage());
        assertFalse(response.getBody().getMessage().contains("internal"));
    }

    @Test
    void malformedJsonReturnsSafeBadRequest() {
        var input = new MockHttpInputMessage(
                "{}".getBytes(StandardCharsets.UTF_8));
        var response = handler.handleBadJson(
                new HttpMessageNotReadableException("parser internals", input));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(
                "Malformed or invalid request body.",
                response.getBody().getMessage());
    }

    @Test
    void uploadLimitReturnsPayloadTooLarge() {
        var response = handler.handleUploadTooLarge(
                new MaxUploadSizeExceededException(1024));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, response.getStatusCode());
        assertEquals(
                "Uploaded file exceeds the maximum allowed size.",
                response.getBody().getMessage());
    }

    @Test
    void accessDeniedReturnsForbiddenWithoutInternalMessage() {
        var response = handler.handleAccessDenied(
                new AccessDeniedException("internal permission detail"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("Access denied.", response.getBody().getMessage());
    }
}
