
package com.aref.mineral_store.product.dto;

import com.aref.mineral_store.product.ProductCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

// PUT request
public record ProductUpdateRequest(

        @NotBlank(message = "Product name is required")
        @Size(max = 150, message = "Product name must not exceed 150 characters")
        String name,

        @NotNull(message = "Product price is required")
        @DecimalMin(value = "0.01", message = "Product price must be greater than zero")
        @Digits(integer = 10, fraction = 2,
                message = "Product price must have at most 10 integer digits and 2 decimal places")
        BigDecimal price,

        @NotNull(message = "Product category is required")
        ProductCategory category,

        String description,

        @NotNull(message = "Product active status is required")
        Boolean active,

        String code,

        BigDecimal weightGrams,

        String dimensions

) {}
