package com.aref.mineral_store.product;

import java.nio.file.Path;

public record ProductImageFile(
        Path path,
        String contentType
) {
}