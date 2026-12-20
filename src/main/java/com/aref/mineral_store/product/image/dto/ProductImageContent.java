package com.aref.mineral_store.product.image.dto;

import org.springframework.core.io.Resource;

public record ProductImageContent(
        Resource resource,
        String contentType
) {}