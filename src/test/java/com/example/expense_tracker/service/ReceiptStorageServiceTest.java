package com.example.expense_tracker.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceiptStorageServiceTest {

    private final ReceiptStorageService storage =
            new ReceiptStorageService("uploads", "", "", "");

    @Test
    void jpgTemporaryFileUsesUuidName() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../../client-name.jpg",
                "application/octet-stream",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3});

        Path temporaryFile = storage.saveTemporaryImage(file);
        try {
            String fileName = temporaryFile.getFileName().toString();
            String uuid = fileName.substring(0, fileName.length() - 4);

            assertEquals(".jpg", fileName.substring(fileName.length() - 4));
            assertTrue(Files.isRegularFile(temporaryFile));
            UUID.fromString(uuid);
        } finally {
            storage.deleteTemporary(temporaryFile);
        }
    }

    @Test
    void pngTemporaryFileIsAllowed() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "anything.exe",
                "application/octet-stream",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47,
                        0x0D, 0x0A, 0x1A, 0x0A, 1});

        Path temporaryFile = storage.saveTemporaryImage(file);
        storage.deleteTemporary(temporaryFile);
        assertTrue(temporaryFile.getFileName().toString().endsWith(".png"));
    }

    @Test
    void pdfTemporaryFileIsRejected() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "receipt.pdf",
                "application/pdf",
                new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D});

        assertThrows(
                IllegalArgumentException.class,
                () -> storage.saveTemporaryImage(file));
    }
}
