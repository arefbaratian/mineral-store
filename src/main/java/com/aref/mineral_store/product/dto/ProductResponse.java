
package com.aref.mineral_store.product.dto;

import com.aref.mineral_store.product.ProductCategory;

import java.math.BigDecimal;

// Used when returning product information to clients. (GET / POST / PUT / PATCH)
public record ProductResponse(

        Long id,
        String name,
        BigDecimal price,
        ProductCategory category,
        String description,
        boolean active,
        String code,
        BigDecimal weightGrams,
        String dimensions,
        String languageCode

) {}
