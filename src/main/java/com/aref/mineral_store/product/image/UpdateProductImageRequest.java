package com.aref.mineral_store.product.image;

public record UpdateProductImageRequest(
        Integer displayOrder,
        Boolean primary
) {
}