package com.aref.mineral_store.product;

public record ProductImageResponse(
        Long id,
        String originalFilename,
        String contentType,
        Integer displayOrder,
        boolean primary
) {
}