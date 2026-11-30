package com.aref.mineral_store.product.image;

import java.nio.file.Path;

public record ProductImageFile(
        Path path,
        String contentType
) {
}