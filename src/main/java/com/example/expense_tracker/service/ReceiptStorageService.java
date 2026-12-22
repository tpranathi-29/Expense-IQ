package com.example.expense_tracker.service;

import com.example.expense_tracker.exception.ResourceNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.stream.Collectors;

@Service
public class ReceiptStorageService {

    private static final Logger log =
            LoggerFactory.getLogger(ReceiptStorageService.class);

    // Same limit as spring.servlet.multipart.max-file-size
    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;

    // First bytes of real JPEG / PNG files ("magic numbers")
    private static final byte[] JPEG_MAGIC = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
    };

    private static final byte[] PNG_MAGIC = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    // =====================================================
    // Allowed receipt types
    // =====================================================

    public enum ReceiptType {

        JPEG(".jpg", "image/jpeg", true),
        PNG(".png", "image/png", true);

        private final String extension;
        private final String contentType;
        private final boolean ocrSupported;

        ReceiptType(String extension, String contentType, boolean ocrSupported) {
            this.extension = extension;
            this.contentType = contentType;
            this.ocrSupported = ocrSupported;
        }

        public String extension() {
            return extension;
        }

        public String contentType() {
            return contentType;
        }

        public boolean ocrSupported() {
            return ocrSupported;
        }
    }

    // Result of saving a new receipt
    public record StoredReceipt(String fileName, ReceiptType type) {
    }

    // Everything the controller needs to send a receipt back to the browser
    public record ReceiptFile(
            byte[] content,
            String contentType,
            boolean inline,
            String downloadName) {
    }

    private final Path uploadDir;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final RestClient restClient = RestClient.create();

    public ReceiptStorageService(
            @Value("${file.upload-dir:uploads}") String uploadDirectory,
            @Value("${cloudinary.cloud-name:}") String cloudName,
            @Value("${cloudinary.api-key:}") String apiKey,
            @Value("${cloudinary.api-secret:}") String apiSecret) {

        this.uploadDir = Paths.get(uploadDirectory)
                .toAbsolutePath()
                .normalize();
        this.cloudName = cloudName;
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
    }

    // =====================================================
    // Save a receipt permanently (random name, never the
    // name the user sent)
    // =====================================================

    public StoredReceipt store(MultipartFile file) {

        ReceiptType type = detectType(file);
        requireCloudinaryConfiguration();
        String publicId = UUID.randomUUID().toString();
        String timestamp = Long.toString(System.currentTimeMillis() / 1000);
        Map<String, String> signedParameters = Map.of(
                "public_id", publicId,
                "timestamp", timestamp);
        try {
            MultipartBodyBuilder body = new MultipartBodyBuilder();
            body.part("file", new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return "receipt" + type.extension();
                }
            }).contentType(MediaType.parseMediaType(type.contentType()));
            body.part("api_key", apiKey);
            body.part("public_id", publicId);
            body.part("timestamp", timestamp);
            body.part("signature", signature(signedParameters));

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                    .uri("https://api.cloudinary.com/v1_1/{cloud}/auto/upload", cloudName)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body.build())
                    .retrieve()
                    .body(Map.class);

            if (response == null || response.get("secure_url") == null
                    || response.get("resource_type") == null
                    || response.get("public_id") == null) {
                throw new IllegalStateException("Cloudinary returned an incomplete upload response");
            }
            String reference = String.join("|",
                    "cloudinary",
                    type.name(),
                    response.get("resource_type").toString(),
                    response.get("public_id").toString(),
                    response.get("secure_url").toString());
            return new StoredReceipt(reference, type);
        } catch (IOException | RestClientException exception) {
            log.error("Could not upload receipt to Cloudinary", exception);
            throw new IllegalStateException("Could not save the receipt file. Please try again.");
        }
    }

    // =====================================================
    // Save a short-lived copy for OCR only (images only)
    // =====================================================

    public Path saveTemporaryImage(MultipartFile file) {

        ReceiptType type = detectType(file);

        Path temporaryFile = null;

        try {
            Path temporaryDirectory = Files.createTempDirectory("receipt-ocr-");
            temporaryFile = temporaryDirectory.resolve(
                    UUID.randomUUID() + type.extension());

            try (InputStream in = file.getInputStream()) {
                Files.copy(in, temporaryFile, StandardCopyOption.REPLACE_EXISTING);
            }

            return temporaryFile;

        } catch (IOException exception) {

            log.error("Could not create temporary receipt file", exception);

            deleteTemporary(temporaryFile);

            throw new IllegalStateException(
                    "Could not read the receipt file. Please try again.");
        }
    }

    public void deleteTemporary(Path temporaryFile) {

        if (temporaryFile == null) {
            return;
        }

        try {
            Files.deleteIfExists(temporaryFile);
        } catch (IOException exception) {
            log.warn("Could not delete temporary receipt file");
        }

        Path parent = temporaryFile == null ? null : temporaryFile.getParent();
        if (parent != null && parent.getFileName() != null
                && parent.getFileName().toString().startsWith("receipt-ocr-")) {
            try {
                Files.deleteIfExists(parent);
            } catch (IOException exception) {
                log.warn("Could not delete temporary receipt directory");
            }
        }
    }

    // =====================================================
    // Find a saved receipt (also works for older files that
    // were saved with the old naming style)
    // =====================================================

    public ReceiptFile load(String fileName) {

        if (fileName != null && fileName.startsWith("cloudinary|")) {
            return loadFromCloudinary(fileName);
        }

        Path path = resolveInsideUploadDir(fileName);

        if (!Files.isRegularFile(path)) {
            throw new ResourceNotFoundException(
                    "Receipt file is no longer available");
        }

        ReceiptType type = typeByExtension(
                path.getFileName().toString().toLowerCase(Locale.ROOT));

        try {
            if (type == null) {
                return new ReceiptFile(
                        Files.readAllBytes(path),
                        "application/octet-stream",
                        false,
                        "receipt.bin");
            }
            return new ReceiptFile(
                    Files.readAllBytes(path),
                    type.contentType(),
                    true,
                    "receipt" + type.extension());
        } catch (IOException exception) {
            throw new ResourceNotFoundException("Receipt file is no longer available");
        }
    }

    // =====================================================
    // Delete a saved receipt (never throws)
    // =====================================================

    public void delete(String fileName) {

        try {
            if (fileName != null && fileName.startsWith("cloudinary|")) {
                String[] parts = fileName.split("\\|", 5);
                if (parts.length == 5) deleteFromCloudinary(parts[2], parts[3]);
            } else {
                Files.deleteIfExists(resolveInsideUploadDir(fileName));
            }
        } catch (IOException | RuntimeException exception) {
            log.warn("Could not delete a receipt file", exception);
        }
    }

    private ReceiptFile loadFromCloudinary(String reference) {
        String[] parts = reference.split("\\|", 5);
        if (parts.length != 5) {
            throw new ResourceNotFoundException("Receipt not found");
        }
        try {
            ReceiptType type = ReceiptType.valueOf(parts[1]);
            byte[] content = restClient.get()
                    .uri(parts[4])
                    .retrieve()
                    .body(byte[].class);
            if (content == null) throw new ResourceNotFoundException("Receipt file is no longer available");
            return new ReceiptFile(content, type.contentType(), type.ocrSupported(), "receipt" + type.extension());
        } catch (IllegalArgumentException | RestClientException exception) {
            log.warn("Could not retrieve receipt from Cloudinary", exception);
            throw new ResourceNotFoundException("Receipt file is no longer available");
        }
    }

    private void deleteFromCloudinary(String resourceType, String publicId) {
        requireCloudinaryConfiguration();
        String timestamp = Long.toString(System.currentTimeMillis() / 1000);
        Map<String, String> parameters = Map.of("public_id", publicId, "timestamp", timestamp);
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("api_key", apiKey);
        body.add("public_id", publicId);
        body.add("timestamp", timestamp);
        body.add("signature", signature(parameters));
        restClient.post()
                .uri("https://api.cloudinary.com/v1_1/{cloud}/{resourceType}/destroy", cloudName, resourceType)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    private String signature(Map<String, String> parameters) {
        String canonical = new TreeMap<>(parameters).entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&")) + apiSecret;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-1 is unavailable", exception);
        }
    }

    private void requireCloudinaryConfiguration() {
        if (cloudName.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            throw new IllegalStateException(
                    "Receipt uploads require CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET.");
        }
    }

    // =====================================================
    // Helpers
    // =====================================================

    private ReceiptType detectType(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Receipt file is required");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException(
                    "Receipt file must be 10 MB or smaller");
        }

        byte[] header;

        try (InputStream in = file.getInputStream()) {
            header = in.readNBytes(8);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not read the receipt file. Please try again.");
        }

        // We look at the real file content. The file name and the
        // Content-Type header are sent by the client and can be faked.
        if (startsWith(header, JPEG_MAGIC)) {
            return ReceiptType.JPEG;
        }

        if (startsWith(header, PNG_MAGIC)) {
            return ReceiptType.PNG;
        }

        throw new IllegalArgumentException(
                "Only JPG and PNG receipts are allowed");
    }

    private boolean startsWith(byte[] data, byte[] prefix) {

        if (data.length < prefix.length) {
            return false;
        }

        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }

        return true;
    }

    private ReceiptType typeByExtension(String lowerCaseName) {

        if (lowerCaseName.endsWith(".jpg") || lowerCaseName.endsWith(".jpeg")) {
            return ReceiptType.JPEG;
        }

        if (lowerCaseName.endsWith(".png")) {
            return ReceiptType.PNG;
        }

        return null;
    }

    // Blocks "../../something", absolute paths and sub-folders:
    // the file must sit directly inside the upload folder.
    private Path resolveInsideUploadDir(String fileName) {

        if (fileName == null || fileName.isBlank()) {
            throw new ResourceNotFoundException("Receipt not found");
        }

        try {

            Path path = uploadDir.resolve(fileName).normalize();

            if (!uploadDir.equals(path.getParent())) {
                throw new ResourceNotFoundException("Receipt not found");
            }

            return path;

        } catch (InvalidPathException exception) {
            throw new ResourceNotFoundException("Receipt not found");
        }
    }
}