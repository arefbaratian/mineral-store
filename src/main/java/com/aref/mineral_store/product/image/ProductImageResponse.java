package com.aref.mineral_store.product.image;

public record ProductImageResponse(
        Long id,
        String originalFilename,
        String contentType,
        Integer displayOrder,
        boolean primary
) {
}