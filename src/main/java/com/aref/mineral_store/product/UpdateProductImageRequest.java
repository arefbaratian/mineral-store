package com.aref.mineral_store.product;

public record UpdateProductImageRequest(
        Integer displayOrder,
        Boolean primary
) {
}