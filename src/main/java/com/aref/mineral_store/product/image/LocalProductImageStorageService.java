
package com.aref.mineral_store.product.image;

import com.aref.mineral_store.common.exception.ImageStorageException;
import com.aref.mineral_store.common.exception.ResourceNotFoundException;
import java.nio.file.InvalidPathException;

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
        try {
            Path location = Paths.get(storageDirectory)
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(location);

            this.storageLocation = location;

        } catch (IOException | InvalidPathException | SecurityException exception) {
            throw new ImageStorageException(
                    "Could not initialize image storage directory.",
                    exception
            );
        }
    }

    @Override
    public String store(InputStream inputStream) {

        String storageKey = UUID.randomUUID().toString();

        Path destination = resolveStoragePath(storageKey);

        try {
            Files.copy(inputStream, destination);

            return storageKey;

        } catch (IOException | SecurityException exception) {

            // Clean up a potentially partially written file.
            try {
                Files.deleteIfExists(destination);
            } catch (IOException | SecurityException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw new ImageStorageException(
                    "Could not store the uploaded image.",
                    exception
            );
        }
    }

    @Override
    public Resource load(String storageKey) {

        Path filePath = resolveStoragePath(storageKey);

        try {
            if (!Files.isRegularFile(filePath)) {
                throw new ResourceNotFoundException(
                        "Image file not found: " + storageKey
                );
            }

            return new FileSystemResource(filePath);

        } catch (SecurityException exception) {
            throw new ImageStorageException(
                    "Could not access the stored image.",
                    exception
            );
        }
    }

    @Override
    public void delete(String storageKey) {

        Path filePath = resolveStoragePath(storageKey);

        try {
            Files.deleteIfExists(filePath);

        } catch (IOException | SecurityException exception) {
            throw new ImageStorageException(
                    "Could not delete the stored image.",
                    exception
            );
        }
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
