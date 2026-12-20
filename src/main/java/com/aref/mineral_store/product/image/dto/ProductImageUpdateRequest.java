package com.aref.mineral_store.product.image.dto;

import jakarta.validation.constraints.Min;

public record ProductImageUpdateRequest(

        @Min(value = 0, message = "Display order cannot be negative")
        Integer displayOrder,

        Boolean primary

) {}