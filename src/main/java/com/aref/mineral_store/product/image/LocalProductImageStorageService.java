
package com.aref.mineral_store.product.image;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class LocalProductImageStorageService
        implements ProductImageStorageService {

    private final Path storageLocation;

    public LocalProductImageStorageService(
            @Value("${app.storage.location}")
            String storageDirectory
    ) {
        this.storageLocation = Paths.get(storageDirectory)
                .toAbsolutePath()
                .normalize();

        try {
            Files.createDirectories(storageLocation);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Could not initialize image storage directory", e
            );
        }
    }

    @Override
    public String store(InputStream inputStream) throws IOException {

        String storageKey = UUID.randomUUID().toString();

        Path destination = resolveStoragePath(storageKey);

        Files.copy(inputStream, destination);

        return storageKey;
    }

    @Override
    public Resource load(String storageKey) {

        Path filePath = resolveStoragePath(storageKey);

        if (!Files.isRegularFile(filePath)
                || !Files.isReadable(filePath)) {
            throw new IllegalArgumentException(
                    "Image file not found: " + storageKey
            );
        }

        return new FileSystemResource(filePath);
    }

    @Override
    public void delete(String storageKey) throws IOException {

        Path filePath = resolveStoragePath(storageKey);

        Files.deleteIfExists(filePath);
    }

    private Path resolveStoragePath(String storageKey) {

        UUID.fromString(storageKey);

        Path filePath = storageLocation.resolve(storageKey).normalize();

        if (!filePath.startsWith(storageLocation)) {
            throw new IllegalArgumentException("Invalid storage key");
        }

        return filePath;
    }
}
