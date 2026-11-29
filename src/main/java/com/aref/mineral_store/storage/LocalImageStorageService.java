
package com.aref.mineral_store.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class LocalImageStorageService implements ImageStorageService {

    private final Path storageLocation;

    public LocalImageStorageService(
            @Value("${app.storage.location}") String storageLocation) {

        this.storageLocation = Paths.get(storageLocation)
                .toAbsolutePath()
                .normalize();
    }

    @Override
    public String store(MultipartFile file) throws IOException {

        String extension = determineExtension(file);

        String storageKey = UUID.randomUUID() + extension;

        Files.createDirectories(storageLocation);

        Path destination = storageLocation.resolve(storageKey).normalize();

        if (!destination.startsWith(storageLocation)) {
            throw new SecurityException("Invalid storage path");
        }

        try (var inputStream = file.getInputStream()) {
            Files.copy(inputStream, destination);
        }

        return storageKey;
    }

    private static String determineExtension(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Cannot store an empty file");
        }

        if (file.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("File size exceeds 10 MB");
        }

        String contentType = file.getContentType();

        if (contentType == null) {
            throw new IllegalArgumentException("File content type is missing");
        }

        return switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new IllegalArgumentException(
                    "Unsupported image format"
            );
        };
    }

    @Override
    public Path load(String storageKey) {

        if (storageKey == null || storageKey.isBlank()) {
            throw new IllegalArgumentException("Storage key is required");
        }

        Path filePath = storageLocation.resolve(storageKey).normalize();

        if (!filePath.startsWith(storageLocation)) {
            throw new SecurityException("Invalid storage key");
        }

        if (!Files.isRegularFile(filePath)) {
            throw new IllegalArgumentException("Image not found");
        }

        return filePath;
    }

    @Override
    public void delete(String storageKey) throws IOException {

        Path filePath = load(storageKey);

        Files.delete(filePath);
    }
}
